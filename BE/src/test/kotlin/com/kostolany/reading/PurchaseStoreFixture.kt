package com.kostolany.reading

import com.fasterxml.jackson.databind.ObjectMapper
import com.nimbusds.jose.JOSEObjectType
import com.nimbusds.jose.JWSAlgorithm
import com.nimbusds.jose.JWSHeader
import com.nimbusds.jose.JWSObject
import com.nimbusds.jose.Payload
import com.nimbusds.jose.crypto.ECDSASigner
import com.nimbusds.jose.crypto.ECDSAVerifier
import com.nimbusds.jose.crypto.RSASSAVerifier
import com.nimbusds.jwt.SignedJWT
import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import org.bouncycastle.asn1.ASN1ObjectIdentifier
import org.bouncycastle.asn1.DERNull
import org.bouncycastle.asn1.x500.X500Name
import org.bouncycastle.asn1.x509.BasicConstraints
import org.bouncycastle.asn1.x509.Extension
import org.bouncycastle.asn1.x509.KeyUsage
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter
import org.bouncycastle.cert.jcajce.JcaX509v3CertificateBuilder
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder
import java.math.BigInteger
import java.net.InetSocketAddress
import java.net.URLDecoder
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.security.interfaces.ECPrivateKey
import java.security.interfaces.ECPublicKey
import java.security.interfaces.RSAPublicKey
import java.time.Instant
import java.util.Base64
import java.util.Date
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executor
import java.util.concurrent.atomic.AtomicInteger

/** 공식 서명 검사와 제품 HTTP 어댑터를 통과하는 합성 공급자 대역이다. */
internal class PurchaseStoreFixture(private val mapper: ObjectMapper) : AutoCloseable {
    private val random = SecureRandom()
    private val certificates = certificateChain()
    private val unrelated by lazy { certificateChain() }
    private val rsa = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()
    private val appleAuth = ecKey()
    private val encryption = random.generateSeed(32)
    private val search = random.generateSeed(32)
    private val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
    private val responses = ConcurrentHashMap<String, (HttpExchange) -> Unit>()
    private val posted = ConcurrentHashMap<String, AtomicInteger>()
    val requests = AtomicInteger()
    val port: Int
        /** 시험용 서버에 할당된 실제 루프백 포트를 제공한다. */
        get() = server.address.port

    /** 합성 스토어는 숫자 루프백 임시 포트에만 열고 예상 요청만 처리한다. */
    fun start(executor: Executor) {
        server.executor = executor
        server.createContext("/") { exchange ->
            try {
                requests.incrementAndGet()
                when {
                    exchange.requestURI.path == "/token" -> oauth(exchange)
                    exchange.requestURI.path.startsWith("/inApps/") -> {
                        val jwt = authorization(exchange)
                        check(jwt.verify(ECDSAVerifier(appleAuth.public as ECPublicKey)))
                        check(jwt.jwtClaimsSet.audience == listOf("appstoreconnect-v1") && jwt.jwtClaimsSet.getStringClaim("bid") == "synthetic.app")
                        val key = exchange.requestURI.path.substringAfterLast('/')
                        (responses["apple-path/${exchange.requestURI.path}"] ?: responses["apple/$key"] ?: error("Missing Apple fixture"))(exchange)
                    }
                    else -> {
                        check(exchange.requestURI.path.startsWith("/androidpublisher/v3/applications/synthetic.google/"))
                        check(exchange.requestHeaders.getFirst("Authorization") == "Bearer synthetic-android-access")
                        val key = exchange.requestURI.path.substringAfterLast('/')
                        if (exchange.requestMethod == "POST") posted.computeIfAbsent(key.substringBefore(":acknowledge")) { AtomicInteger() }.incrementAndGet()
                        (responses["google/$key"] ?: error("Missing Google fixture"))(exchange)
                    }
                }
            } catch (_: Exception) {
                runCatching { respond(exchange, 500, emptyMap<String, String>()) }
            } finally {
                exchange.close()
            }
        }
        server.start()
    }

    /** 대역과 시험 실행기의 수명을 구별하여 서버 포트만 닫는다. */
    override fun close() = server.stop(0)

    /** 실행 중 생성한 신뢰 루트와 격리 HTTP 원점만 설정으로 제공한다. */
    fun properties(): Map<String, String> {
        val base = "app.membership.verification"
        val origin = "http://127.0.0.1:$port"
        return mapOf(
            "app.membership.verification-scheduled" to "false",
            "$base.encryption-key-id" to "synthetic",
            "$base.encryption-keys.synthetic" to encode(encryption),
            "$base.identity-key" to encode(search),
            "$base.apple-roots[0]" to encode(certificates.root.encoded),
            "$base.apple-app-id" to "4321",
            "$base.apple-issuer" to "synthetic-issuer",
            "$base.apple-key-id" to "synthetic-key",
            "$base.apple-private-key" to encode(appleAuth.private.encoded),
            "$base.google-account" to "synthetic@example.test",
            "$base.google-private-key" to encode(rsa.private.encoded),
            "$base.apple-local-origin" to origin,
            "$base.google-local-origin" to origin,
        )
    }

    /** Apple의 합성 결과를 정상 신뢰 체인 또는 별도 미신뢰 체인으로 서명한다. */
    fun apple(
        original: String,
        order: String,
        product: String,
        buyer: UUID?,
        now: Instant,
        untrusted: Boolean = false,
        environment: String = "Production",
        app: String = "synthetic.app",
        signedOffset: Long = 0,
        revoked: Instant? = null,
    ): String = sign(
        mapOf(
            "transactionId" to order, "originalTransactionId" to original, "appAccountToken" to buyer,
            "bundleId" to app, "environment" to environment, "productId" to product, "subscriptionGroupIdentifier" to "group",
            "type" to "Auto-Renewable Subscription", "inAppOwnershipType" to "PURCHASED", "quantity" to 1,
            "purchaseDate" to now.minusSeconds(60).toEpochMilli(), "expiresDate" to now.plusSeconds(86_400).toEpochMilli(),
            "signedDate" to now.plusSeconds(signedOffset).toEpochMilli(), "price" to 6980, "currency" to "SGD",
            "revocationDate" to revoked?.toEpochMilli(),
        ),
        if (untrusted) unrelated else certificates,
    )

    /** Apple V2 통지 envelope와 내부 거래를 각각 합성 체인으로 검증 가능하게 서명한다. */
    fun appleNotification(
        id: UUID,
        type: String,
        signed: String? = null,
        app: String = "synthetic.app",
        environment: String = "Production",
        untrusted: Boolean = false,
    ): String = sign(
        mapOf(
            "notificationUUID" to id,
            "notificationType" to type,
            "version" to "2.0",
            "signedDate" to Instant.now().toEpochMilli(),
            "data" to mapOf("bundleId" to app, "appAppleId" to 4321, "environment" to environment, "signedTransactionInfo" to signed),
        ),
        if (untrusted) unrelated else certificates,
    )

    /** 서버의 현재 구독 조회 내용과 서명된 거래를 명시적으로 연결한다. */
    fun appleStatus(original: String, signed: String, status: Int = 1) {
        responses["apple/$original"] = { exchange ->
            respond(
                exchange,
                200,
                mapOf(
                    "bundleId" to "synthetic.app",
                    "environment" to "Production",
                    "appAppleId" to 4321,
                    "data" to listOf(
                        mapOf(
                            "subscriptionGroupIdentifier" to "group",
                            "lastTransactions" to listOf(
                                mapOf("originalTransactionId" to original, "signedTransactionInfo" to signed, "status" to status),
                            ),
                        ),
                    ),
                ),
            )
        }
    }

    /** Google 응답을 시험 분기에 맞게 구성하며 API의 실제 JSON 구조를 유지한다. */
    fun google(
        token: String,
        buyer: String?,
        product: String,
        order: String?,
        now: Instant,
        state: String = "ACTIVE",
        acknowledged: Boolean = false,
        before: (() -> Unit)? = null,
        test: Boolean = false,
        deferred: String? = null,
        replacement: String? = null,
        predecessor: String? = null,
        previous: Pair<String, String>? = null,
        expires: Instant = now.plusSeconds(86_400),
    ) {
        val lines = listOfNotNull(
            mapOf(
                "productId" to product,
                "latestSuccessfulOrderId" to order,
                "expiryTime" to expires.toString().takeIf { state != "PENDING" },
                "offerDetails" to mapOf("basePlanId" to "base"),
                "autoRenewingPlan" to mapOf("autoRenewEnabled" to true),
                "deferredItemReplacement" to deferred?.let { mapOf("productId" to it) },
            ).filterValues { it != null },
            replacement?.let { mapOf("productId" to it, "offerDetails" to mapOf("basePlanId" to "base")) },
            previous?.let { (id, oldOrder) ->
                mapOf(
                    "productId" to id,
                    "latestSuccessfulOrderId" to oldOrder,
                    "expiryTime" to now.minusSeconds(1).toString(),
                    "offerDetails" to mapOf("basePlanId" to "base"),
                    "autoRenewingPlan" to mapOf("autoRenewEnabled" to false),
                )
            },
        )
        val response = mapOf(
            "kind" to "androidpublisher#subscriptionPurchaseV2",
            "subscriptionState" to "SUBSCRIPTION_STATE_$state",
            "acknowledgementState" to if (acknowledged) "ACKNOWLEDGEMENT_STATE_ACKNOWLEDGED" else "ACKNOWLEDGEMENT_STATE_PENDING",
            "startTime" to now.minusSeconds(60).toString().takeIf { state != "PENDING" },
            "externalAccountIdentifiers" to buyer?.let { mapOf("obfuscatedExternalAccountId" to it) },
            "lineItems" to lines,
            "testPurchase" to emptyMap<String, String>().takeIf { test },
            "linkedPurchaseToken" to predecessor,
        ).filterValues { it != null }
        responses["google/$token"] = { exchange ->
            before?.invoke()
            respond(exchange, 200, response)
        }
    }

    /** 응답을 잃는 확인 통지와 정상 통지의 호출 수를 독립적으로 관측한다. */
    fun acknowledgement(token: String, handle: (HttpExchange) -> Unit) {
        responses["google/$token:acknowledge"] = handle
    }

    /** 각 토큰의 통지 횟수를 공급자 대역이 관측한 요청으로 계산한다. */
    fun acknowledgements(token: String): Int = posted[token]?.get() ?: 0

    /** 이력·지연·실패를 실제 인증된 HTTP 경로별로 통제한다. */
    fun appleRoute(path: String, handle: (HttpExchange) -> Unit) {
        responses["apple-path/$path"] = handle
    }

    /** 현재 상태 대역도 송신과 DB 잠금 경계를 latch로 관측할 수 있다. */
    fun googleRoute(token: String, handle: (HttpExchange) -> Unit) {
        responses["google/$token"] = handle
    }

    /** 합성 JSON 전송은 서명 검증을 통과한 동일 대역 응답을 사용한다. */
    fun reply(exchange: HttpExchange, status: Int, value: Any) = respond(exchange, status, value)

    /** 제한·장애·조회 불가를 공급자가 정의한 오류 응답으로 합성한다. */
    fun googleFailure(token: String, status: Int, retryAfter: String? = null, reason: String? = null) {
        responses["google/$token"] = { exchange ->
            retryAfter?.let { exchange.responseHeaders.set("Retry-After", it) }
            val error = reason?.let { mapOf("error" to mapOf("errors" to listOf(mapOf("reason" to it)))) }.orEmpty()
            respond(exchange, status, error)
        }
    }

    /** 응답 조각을 계속 보내므로 단순한 소켓 유휴 제한으로는 호출이 종료되지 않는다. */
    fun googleTrickle(token: String, entered: java.util.concurrent.CountDownLatch, release: java.util.concurrent.CountDownLatch) {
        responses["google/$token"] = { exchange ->
            exchange.responseHeaders.set("Content-Type", "application/json")
            exchange.sendResponseHeaders(200, 0)
            exchange.responseBody.use { body ->
                body.write('{'.code)
                body.flush()
                entered.countDown()
                while (!release.await(500, java.util.concurrent.TimeUnit.MILLISECONDS)) {
                    body.write(' '.code)
                    body.flush()
                }
                body.write('}'.code)
            }
        }
    }

    /** 저장·전송하는 외부 자격을 검사하되 원문을 로그에 출력하지 않는다. */
    private fun oauth(exchange: HttpExchange) {
        val form = exchange.requestBody.readNBytes(16_384).decodeToString()
        val encoded = form.substringAfter("&assertion=")
        val jwt = SignedJWT.parse(URLDecoder.decode(encoded, Charsets.UTF_8))
        check(jwt.verify(RSASSAVerifier(rsa.public as RSAPublicKey)))
        check(jwt.jwtClaimsSet.audience == listOf("https://oauth2.googleapis.com/token"))
        check(jwt.jwtClaimsSet.getStringClaim("scope") == "https://www.googleapis.com/auth/androidpublisher")
        respond(exchange, 200, mapOf("access_token" to "synthetic-android-access", "expires_in" to 3600, "token_type" to "Bearer"))
    }

    /** 어댑터가 보낸 Apple 요청 서명을 독립적으로 확인한다. */
    private fun authorization(exchange: HttpExchange): SignedJWT = SignedJWT.parse(exchange.requestHeaders.getFirst("Authorization").removePrefix("Bearer "))

    /** HTTP 응답은 필요한 헤더와 제한된 합성 본문을 전송한다. */
    private fun respond(exchange: HttpExchange, status: Int, value: Any) {
        val bytes = mapper.writeValueAsBytes(value)
        exchange.responseHeaders.set("Content-Type", "application/json")
        exchange.sendResponseHeaders(status, bytes.size.toLong())
        exchange.responseBody.use { it.write(bytes) }
    }

    /** 시험용 JWS에도 Apple이 검사하는 전체 인증 체인을 넣는다. */
    private fun sign(value: Any, chain: SyntheticAppleChain): String = JWSObject(
        JWSHeader.Builder(JWSAlgorithm.ES256).type(JOSEObjectType.JWT).x509CertChain(listOf(chain.leaf, chain.intermediate, chain.root).map { com.nimbusds.jose.util.Base64.encode(it.encoded) }).build(),
        Payload(mapper.writeValueAsString(value)),
    ).apply { sign(ECDSASigner(chain.signer.private as ECPrivateKey)) }.serialize()

    /** 각 시험 프로세스에서 별도의 EC 서명 키를 생성한다. */
    private fun ecKey(): KeyPair = KeyPairGenerator.getInstance("EC").apply { initialize(java.security.spec.ECGenParameterSpec("secp256r1")) }.generateKeyPair()

    /** 공식 PKIX 및 Apple 확장 검사에 필요한 합성 루트·중간·리프를 생성한다. */
    private fun certificateChain(): SyntheticAppleChain {
        val root = ecKey()
        val ca = ecKey()
        val leaf = ecKey()
        val rootName = X500Name("CN=Synthetic Root")
        val caName = X500Name("CN=Synthetic Store CA")
        val leafName = X500Name("CN=Synthetic Transaction Signer")
        return SyntheticAppleChain(
            leaf,
            certificate(leaf, leafName, ca, caName, false, "1.2.840.113635.100.6.11.1"),
            certificate(ca, caName, root, rootName, true, "1.2.840.113635.100.6.2.1"),
            certificate(root, rootName, root, rootName, true, null),
        )
    }

    /** 연결과 사용 목적이 검증되는 합성 서명 인증서를 만든다. */
    private fun certificate(subject: KeyPair, name: X500Name, issuer: KeyPair, issuerName: X500Name, ca: Boolean, oid: String?): X509Certificate {
        val now = Instant.now()
        val builder = JcaX509v3CertificateBuilder(
            issuerName,
            BigInteger(128, random),
            Date.from(now.minusSeconds(3600)),
            Date.from(now.plusSeconds(86_400)),
            name,
            subject.public,
        ).addExtension(Extension.basicConstraints, true, BasicConstraints(ca))
            .addExtension(Extension.keyUsage, true, KeyUsage(if (ca) KeyUsage.keyCertSign or KeyUsage.cRLSign else KeyUsage.digitalSignature))
        oid?.let { builder.addExtension(ASN1ObjectIdentifier(it), false, DERNull.INSTANCE) }
        return JcaX509CertificateConverter().getCertificate(builder.build(JcaContentSignerBuilder("SHA256withECDSA").build(issuer.private)))
    }

    /** 부트스트랩이 읽는 합성 인증서와 일회용 키의 표현을 통일한다. */
    private fun encode(bytes: ByteArray): String = Base64.getEncoder().encodeToString(bytes)
}

/** 합성 체인의 키는 현재 시험 프로세스에서만 사용한다. */
private class SyntheticAppleChain(val signer: KeyPair, val leaf: X509Certificate, val intermediate: X509Certificate, val root: X509Certificate)
