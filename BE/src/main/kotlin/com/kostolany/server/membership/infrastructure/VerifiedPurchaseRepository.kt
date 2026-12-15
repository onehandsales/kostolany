package com.kostolany.server.membership.infrastructure

import com.kostolany.server.membership.application.StorePlan
import com.kostolany.server.membership.application.StoreScope
import com.kostolany.server.membership.application.StoreVerificationFailure
import com.kostolany.server.membership.application.VerifiedStoreItem
import com.kostolany.server.membership.application.VerifiedStorePurchase
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import java.time.Instant
import java.util.UUID

/** 검증된 구독 행의 소유권과 마지막 공급자 관측값을 사용한다. */
internal class LedgerSubscription(val id: UUID, val actor: UUID, val digest: ByteArray, val signedAt: Instant?, val version: Long)

/** 경제 거래의 최초 확인 식별자와 시각은 새 HTTP 요청에 의해 변하지 않는다. */
internal data class LedgerTransaction(val id: UUID, val actor: UUID, val subscription: UUID, val offer: UUID, val confirmed: Instant)

/** 불변 매핑과 공급자가 확인한 현재 또는 예약 항목의 대응이다. */
internal data class LedgerOffer(val id: UUID, val plan: StorePlan, val tier: String, val period: String)

/** 전체 구독의 항목과 그 항목을 입증한 경제 거래를 함께 저장한다. */
internal data class SubscriptionItemChange(val offer: UUID, val item: VerifiedStoreItem, val proof: UUID?)

/** 공급자 조회 결과를 기존 거래·구독·전체 항목 원본에 원자적으로 반영한다. */
@Repository
internal class VerifiedPurchaseRepository(private val jdbc: JdbcTemplate) {
    /** 두 토큰은 같은 범위에서 조회하며 타인의 소유권은 확인만 한다. */
    fun subscriptions(scope: StoreScope, key: ByteArray, predecessor: ByteArray?): List<LedgerSubscription> = jdbc.query(
        """
        SELECT id,user_id,snapshot_digest,provider_signed_at,version FROM app.subscription
        WHERE provider=? AND environment=? AND app_identifier=? AND provider_key_digest IN (?,?)
        ORDER BY id
        """.trimIndent(),
        { r, _ -> LedgerSubscription(r.uuid("id")!!, r.uuid("user_id")!!, r.getBytes("snapshot_digest"), r.instant("provider_signed_at"), r.getLong("version")) },
        scope.provider,
        scope.environment,
        scope.app,
        key,
        predecessor ?: key,
    )

    /** 동일 키와 이전 키를 원본 digests와 함께 구분한다. */
    fun subscription(scope: StoreScope, key: ByteArray): LedgerSubscription? = subscriptions(scope, key, null).singleOrNull()

    /** 같은 계정 구독만 UUID 순서로 잠그며 다른 계정의 행에 대기하지 않는다. */
    fun lockOwned(actor: UUID, ids: List<UUID>) {
        if (ids.isEmpty()) return
        jdbc.query(
            "SELECT id FROM app.subscription WHERE user_id=? AND id=ANY(?::uuid[]) ORDER BY id FOR NO KEY UPDATE",
            { r, _ -> r.uuid("id") },
            actor,
            ids.joinToString(",", "{", "}"),
        )
    }

    /** 판매가 끝난 매핑도 검증한 과거 거래의 의미를 확인하는 데 사용한다. */
    fun offers(scope: StoreScope, products: Set<String>): List<LedgerOffer> = jdbc.query(
        """
        SELECT id,product_id,base_plan_id,store_offer_id,subscription_group_id,tier,period
        FROM app.product_offer WHERE provider=? AND environment=? AND app_identifier=? AND product_id=ANY(?::text[])
        ORDER BY mapping_version DESC,id
        """.trimIndent(),
        { r, _ -> LedgerOffer(r.uuid("id")!!, r.plan(), r.getString("tier"), r.getString("period")) },
        scope.provider,
        scope.environment,
        scope.app,
        products.joinToString(",", "{", "}") { "\"" + it.replace("\\", "\\\\").replace("\"", "\\\"") + "\"" },
    )

    /** 거래의 불변 상품을 확인할 때 사전의 표시 가격이나 판매 상태를 사용하지 않는다. */
    fun offer(id: UUID): LedgerOffer? = jdbc.query(
        "SELECT id,product_id,base_plan_id,store_offer_id,subscription_group_id,tier,period FROM app.product_offer WHERE id=?",
        { r, _ -> LedgerOffer(r.uuid("id")!!, r.plan(), r.getString("tier"), r.getString("period")) },
        id,
    ).singleOrNull()

    /** 이미 확정된 경제 거래는 공급자와 환경의 유일 키로 복구한다. */
    fun transaction(scope: StoreScope, order: String): LedgerTransaction? = jdbc.query(
        """
        SELECT id,user_id,subscription_id,offer_id,first_verified_at FROM app.verified_transaction
        WHERE provider=? AND environment=? AND provider_transaction_id=?
        """.trimIndent(),
        { r, _ -> LedgerTransaction(r.uuid("id")!!, r.uuid("user_id")!!, r.uuid("subscription_id")!!, r.uuid("offer_id")!!, r.instant("first_verified_at")!!) },
        scope.provider,
        scope.environment,
        order,
    ).singleOrNull()

    /** 이미 성공으로 제공된 과거 주문만 현재 효력이 없어도 결과로 복구한다. */
    fun wasConfirmed(actor: UUID, transaction: UUID): Boolean = checkNotNull(
        jdbc.queryForObject(
            "SELECT EXISTS (SELECT 1 FROM app.purchase_operation WHERE user_id=? AND result_transaction_id=? AND state='confirmed')",
            Boolean::class.java,
            actor,
            transaction,
        ),
    )

    /** 과거 구독과 독립된 새 검증 구독을 원본 토큰 유일성 아래 만든다. */
    fun insertSubscription(
        id: UUID,
        actor: UUID,
        scope: StoreScope,
        key: ByteArray,
        sealed: ByteArray,
        predecessor: UUID?,
        result: VerifiedStorePurchase,
        snapshot: ByteArray,
        now: Instant,
    ): Boolean = jdbc.update(
        """
        INSERT INTO app.subscription(id,user_id,provider,environment,app_identifier,provider_key_digest,provider_key_ciphertext,predecessor_id,
            provider_state,normalized_state,snapshot_digest,provider_signed_at,verified_at,ack_state)
        VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?)
        ON CONFLICT(provider,environment,app_identifier,provider_key_digest) DO NOTHING
        """.trimIndent(),
        id, actor, scope.provider, scope.environment, scope.app, key, sealed, predecessor,
        result.providerState, result.state, snapshot, result.signedAt?.sql(), now.sql(), if (result.ack == "pending") "notApplicable" else result.ack,
    ) == 1

    /** 현재 검증은 해당 구독의 실패와 예약만 갱신하고 사실 변경 때만 버전을 늘린다. */
    fun observeSubscription(id: UUID, actor: UUID, result: VerifiedStorePurchase, snapshot: ByteArray, version: Long, now: Instant, refreshAt: Instant?) {
        check(
            jdbc.update(
                """
            UPDATE app.subscription SET provider_state=?,normalized_state=?,snapshot_digest=?,
              provider_signed_at=coalesce(?,provider_signed_at),verified_at=?,version=?,updated_at=?,
              ack_state=CASE WHEN ? THEN 'acknowledged' ELSE ack_state END,
              ack_next_at=CASE WHEN ? THEN NULL ELSE ack_next_at END,
              refresh_next_at=?,refresh_attempts=0,refresh_first_failed_at=NULL,
              refresh_error_code=CASE WHEN ? THEN NULL ELSE 'REFRESH_COMPLETE' END
            WHERE id=? AND user_id=?
                """.trimIndent(),
                result.providerState, result.state, snapshot, result.signedAt?.sql(), now.sql(), version, now.sql(),
                result.ack == "acknowledged", result.ack == "acknowledged", refreshAt?.sql(), refreshAt != null, id, actor,
            ) == 1,
        )
    }

    /** 같은 공급자 주문은 다른 의도에서 검증해도 하나의 경제 거래로 합류한다. */
    fun record(
        scope: StoreScope,
        actor: UUID,
        subscription: UUID,
        offer: LedgerOffer,
        item: VerifiedStoreItem,
        origin: UUID?,
        evidence: ByteArray,
        now: Instant,
        refreshExisting: Boolean = true,
    ): LedgerTransaction {
        val order = checkNotNull(item.order)
        val previously = transaction(scope, order)
        val existing = previously ?: insertTransaction(scope, actor, subscription, offer, item, origin, evidence, now)
        if (existing.actor != actor) throw StoreVerificationFailure("PURCHASE_ACCOUNT_MISMATCH", true)
        val storedOffer = if (offer.id == existing.offer) offer else offer(existing.offer)
        if (existing.subscription != subscription || storedOffer?.plan != offer.plan || storedOffer.tier != offer.tier || storedOffer.period != offer.period) {
            throw StoreVerificationFailure("PURCHASE_PRODUCT_MISMATCH", true)
        }
        if (previously != null && refreshExisting) {
            jdbc.update(
                """
                UPDATE app.verified_transaction SET last_verified_at=?,updated_at=?,revoked_at=?,revocation_kind=?,
                   period_start=coalesce(period_start,?),period_end=coalesce(period_end,?)
                WHERE id=? AND user_id=?
                """.trimIndent(),
                now.sql(), now.sql(), item.revoked?.sql(), "providerRevocation".takeIf { item.revoked != null },
                item.purchased?.takeIf { scope.provider == "apple" }?.sql(),
                item.end?.takeUnless { scope.provider == "google" && item.grace != null }?.sql(),
                existing.id, actor,
            )
        }
        return existing
    }

    /** 검증 완료된 주문의 최초 확정 기록을 같은 트랜잭션에서 만든다. */
    private fun insertTransaction(
        scope: StoreScope,
        actor: UUID,
        subscription: UUID,
        offer: LedgerOffer,
        item: VerifiedStoreItem,
        origin: UUID?,
        evidence: ByteArray,
        now: Instant,
    ): LedgerTransaction {
        val id = UUID.randomUUID()
        val inserted = jdbc.update(
            """
            INSERT INTO app.verified_transaction(id,user_id,subscription_id,provider,environment,provider_transaction_id,offer_id,origin_operation_id,
                purchased_at,period_start,period_end,amount,currency,amount_source,evidence_digest,first_verified_at,last_verified_at,revoked_at,revocation_kind)
            VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?) ON CONFLICT(provider,environment,provider_transaction_id) DO NOTHING
            """.trimIndent(),
            id, actor, subscription, scope.provider, scope.environment, item.order, offer.id, origin,
            item.purchased?.sql(), item.purchased?.takeIf { scope.provider == "apple" }?.sql(),
            item.end?.takeUnless { scope.provider == "google" && item.grace != null }?.sql(),
            item.amount, item.currency, "appleTransaction".takeIf { item.amount != null }, evidence, now.sql(), now.sql(),
            item.revoked?.sql(), "providerRevocation".takeIf { item.revoked != null },
        )
        return if (inserted == 1) LedgerTransaction(id, actor, subscription, offer.id, now) else checkNotNull(transaction(scope, checkNotNull(item.order)))
    }

    /** 전체 항목 집합을 바꿀 때에만 같은 거래 안에서 교체한다. */
    fun replaceItems(subscription: UUID, items: List<SubscriptionItemChange>) {
        jdbc.update("DELETE FROM app.subscription_item WHERE subscription_id=?", subscription)
        if (items.isEmpty()) return
        jdbc.batchUpdate(
            """
            INSERT INTO app.subscription_item(subscription_id,offer_id,item_role,access_from,access_until,grace_until,effective_at,auto_renew,revoked_at,proof_transaction_id)
            VALUES(?,?,?,?,?,?,?,?,?,?)
            """.trimIndent(),
            items.map { (offer, item, proof) ->
                arrayOf<Any?>(subscription, offer, if (item.scheduled) "scheduled" else "current", item.start?.sql(), item.end?.sql(), item.grace?.sql(), item.effective?.sql(), item.autoRenew, item.revoked?.sql(), proof)
            },
        )
    }

    /** Google의 서비스 제공 확정과 같은 거래에서 확인 작업을 처음 한 번 예약한다. */
    fun scheduleAck(subscription: UUID, actor: UUID, started: Instant?, now: Instant) {
        jdbc.update(
            """
            UPDATE app.subscription SET ack_state='pending',ack_next_at=?,ack_due_at=?,updated_at=?
            WHERE id=? AND user_id=? AND provider='google' AND ack_state='notApplicable'
            """.trimIndent(),
            now.sql(),
            started?.plusSeconds(259_200)?.sql(),
            now.sql(),
            subscription,
            actor,
        )
    }

    /** 실제 교체로 닫힌 옛 토큰은 후속 조회의 지연된 active 응답으로 되살리지 않는다. */
    fun wasReplaced(id: UUID, actor: UUID): Boolean = checkNotNull(
        jdbc.queryForObject(
            """
            SELECT EXISTS (
                SELECT 1 FROM app.subscription old
                JOIN app.subscription replacement ON replacement.predecessor_id=old.id AND replacement.user_id=old.user_id
                JOIN app.verified_transaction t ON t.user_id=replacement.user_id AND t.subscription_id=replacement.id
                WHERE old.id=? AND old.user_id=? AND old.provider='google' AND old.normalized_state='expired'
            )
            """.trimIndent(),
            Boolean::class.java,
            id,
            actor,
        ),
    )

    /** 공급자가 확인한 실제 교체 뒤 이전 구독의 이력은 보존하고 효력만 닫는다. */
    fun retirePredecessor(id: UUID, actor: UUID, now: Instant): Boolean = jdbc.update(
        """
        UPDATE app.subscription SET normalized_state='expired',version=version+1,verified_at=?,updated_at=?
        WHERE id=? AND user_id=? AND normalized_state IN ('active','grace','inactive','pending')
        """.trimIndent(),
        now.sql(),
        now.sql(),
        id,
        actor,
    ) == 1

    /** 조회할 수 없는 본인 토큰의 확인 작업만 중단하고 마지막 검증 사실을 보존한다. */
    fun markLookupUnavailable(id: UUID, actor: UUID, now: Instant) {
        jdbc.update(
            """
            UPDATE app.subscription SET query_unavailable_at=coalesce(query_unavailable_at,?),ack_next_at=NULL,
                ack_state=CASE WHEN ack_state='pending' THEN 'unknown' ELSE ack_state END,updated_at=?
            WHERE id=? AND user_id=? AND provider='google'
            """.trimIndent(),
            now.sql(),
            now.sql(),
            id,
            actor,
        )
    }
}
