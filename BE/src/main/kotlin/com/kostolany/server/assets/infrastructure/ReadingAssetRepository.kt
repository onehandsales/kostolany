package com.kostolany.server.assets.infrastructure
import com.kostolany.server.assets.application.ReadingAsset
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import java.util.UUID
/** Storage 키·URL·공급자 원문을 외부 투영에서 제외한다. */
@Repository
class ReadingAssetRepository(private val jdbc: JdbcTemplate) {
    /** 필요한 사진의 상태와 치수만 읽고 파일이나 업로드를 실행하지 않는다. */
    fun read(ids: Set<UUID>, lock: Boolean = false): List<ReadingAsset> = if (ids.isEmpty()) emptyList() else jdbc.query("SELECT id,uploader_id,purpose,state,width,height,description,version,origin,credit FROM app.asset WHERE id=ANY(?::uuid[]) ORDER BY id${if (lock) " FOR UPDATE" else ""}", { r, _ -> ReadingAsset(r.getObject(1, UUID::class.java), r.getObject(2, UUID::class.java), r.getString(3), r.getString(4), r.getInt(5), r.getInt(6), r.getString(7), r.getLong(8), r.getString(9), r.getString(10)) }, ids.joinToString(",", "{", "}"))
}
