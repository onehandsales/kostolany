package com.kostolany.server.assets.infrastructure

import com.kostolany.server.assets.application.AssetPreparationInput
import com.kostolany.server.assets.application.FinalPhoto
import com.kostolany.server.assets.application.LOCAL_PHOTO_BYTES
import com.kostolany.server.assets.application.LocalPhotoDecoder
import com.kostolany.server.assets.application.LocalPhotoFailure
import org.springframework.stereotype.Component
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import java.util.zip.CRC32
import javax.imageio.IIOImage
import javax.imageio.ImageIO
import javax.imageio.stream.MemoryCacheImageInputStream
import javax.imageio.stream.MemoryCacheImageOutputStream

/** 최종 표현과 검증용 디코더에 넘길 입력을 구분한다. */
private data class InspectedPhoto(val sanitized: ByteArray, val decoderBytes: ByteArray = sanitized)

/** 사진의 실제 구조와 픽셀을 확인하고 사용자 메타데이터가 없는 최종 바이트를 만든다. */
@Component
internal class LocalPhotoImageIo : LocalPhotoDecoder {
    private val pngSignature = byteArrayOf(0x89.toByte(), 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a)

    /** 원본의 선언과 바이트 확인을 거쳐 검증된 신규 또는 복구 결과를 만든다. */
    override fun validate(declared: AssetPreparationInput.File, declaredHash: ByteArray, recoveryHash: ByteArray?, bytes: ByteArray): FinalPhoto {
        if (bytes.size.toLong() < declared.byteSize) {
            if (recoveryHash != null) throw LocalPhotoFailure("RECOVERY_BYTES_MISMATCH")
            if (looksPartial(declared.mimeType, bytes)) throw LocalPhotoFailure("UPLOAD_NOT_OBSERVED", retry = true)
            invalidPhoto()
        }
        val sourceHash = hash(bytes)
        val recovered = recoveryHash
        if (recovered != null && (!MessageDigest.isEqual(recovered, sourceHash) || bytes.size.toLong() != declared.byteSize)) {
            throw LocalPhotoFailure("RECOVERY_BYTES_MISMATCH")
        }
        if (bytes.size.toLong() != declared.byteSize || !MessageDigest.isEqual(declaredHash, sourceHash)) invalidPhoto()
        val inspected = inspect(declared.mimeType, bytes)
        val image = decode(inspected.decoderBytes, declared, recovered != null)
        val finalBytes = when {
            recovered != null -> bytes
            declared.mimeType == "image/webp" -> inspected.sanitized
            else -> encode(image, declared.mimeType)
        }
        return FinalPhoto(finalBytes, declared.copy(byteSize = finalBytes.size.toLong()), hash(finalBytes))
    }

    /** 이미 예약한 최종 파일의 바이트 신원과 실제 이미지 데이터를 재검증한다. */
    override fun validateReserved(declared: AssetPreparationInput.File, expectedHash: ByteArray, recovering: Boolean, bytes: ByteArray): FinalPhoto {
        val actual = hash(bytes)
        if (!MessageDigest.isEqual(expectedHash, actual)) throw LocalPhotoFailure("TRANSFORM_RESULT_CONFLICT")
        decode(inspect(declared.mimeType, bytes).decoderBytes, declared, recovering)
        return FinalPhoto(bytes, declared.copy(byteSize = bytes.size.toLong()), actual)
    }

    /** 형식별 파일 경계와 정적 이미지 조건을 디코드 전에 검사한다. */
    private fun inspect(mime: String, bytes: ByteArray): InspectedPhoto {
        if (bytes.size !in 1..LOCAL_PHOTO_BYTES) invalidPhoto()
        when (mime) {
            "image/jpeg" -> if (bytes.size < 4 || bytes[0] != 0xff.toByte() || bytes[1] != 0xd8.toByte() || bytes[bytes.lastIndex - 1] != 0xff.toByte() || bytes.last() != 0xd9.toByte()) invalidPhoto()
            "image/png" -> return InspectedPhoto(stripPng(bytes))
            "image/webp" -> return stripWebp(bytes)
            else -> invalidPhoto()
        }
        return InspectedPhoto(bytes)
    }

    /** 이미 완결된 단축 객체의 치수 선언 오류와 미완료 전송을 구분한다. */
    private fun looksPartial(mime: String, bytes: ByteArray): Boolean {
        if (bytes.isEmpty()) return true
        return when (mime) {
            "image/jpeg" -> bytes[0] == 0xff.toByte() && (bytes.size < 2 || bytes[1] == 0xd8.toByte()) &&
                (bytes.size < 4 || bytes[bytes.lastIndex - 1] != 0xff.toByte() || bytes.last() != 0xd9.toByte())
            "image/png" -> bytes.indices.take(8).all { bytes[it] == pngSignature[it] } &&
                (bytes.size < 12 || String(bytes, bytes.size - 8, 4, Charsets.US_ASCII) != "IEND")
            "image/webp" -> "RIFF".startsWith(String(bytes, 0, minOf(4, bytes.size), Charsets.US_ASCII)) &&
                (bytes.size < 8 || ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).getInt(4) > bytes.size - 8)
            else -> false
        }
    }

    /** PNG 청크의 CRC와 정적 형식을 검사하고 디코드에는 픽셀과 투명도만 넘긴다. */
    private fun stripPng(bytes: ByteArray): ByteArray {
        if (bytes.size < 45 || !bytes.copyOfRange(0, 8).contentEquals(pngSignature)) invalidPhoto()
        val buffer = ByteBuffer.wrap(bytes)
        val clean = ByteArrayOutputStream(bytes.size)
        clean.write(pngSignature)
        var position = 8
        while (position <= bytes.size - 12) {
            val length = buffer.getInt(position)
            if (length !in 0..(bytes.size - position - 12)) invalidPhoto()
            val kind = String(bytes, position + 4, 4, Charsets.US_ASCII)
            val crc = CRC32()
            crc.update(bytes, position + 4, length + 4)
            if (crc.value.toInt() != buffer.getInt(position + 8 + length)) invalidPhoto()
            if (kind in setOf("acTL", "fcTL", "fdAT")) invalidPhoto()
            if (kind in setOf("IHDR", "PLTE", "tRNS", "IDAT", "IEND")) {
                clean.write(bytes, position, length + 12)
            } else if (kind.first() in 'A'..'Z') {
                invalidPhoto()
            }
            position += length + 12
            if (kind == "IEND" && length == 0 && position == bytes.size) return clean.toByteArray()
        }
        invalidPhoto()
    }

    /** 정적 WebP의 픽셀 및 알파 청크만 남기고 촬영 위치·프로필 등 부가 청크를 제거한다. */
    private fun stripWebp(bytes: ByteArray): InspectedPhoto {
        if (bytes.size < 20 || String(bytes, 0, 4, Charsets.US_ASCII) != "RIFF" || String(bytes, 8, 4, Charsets.US_ASCII) != "WEBP") invalidPhoto()
        val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        if (buffer.getInt(4) != bytes.size - 8) invalidPhoto()
        val image = ByteArrayOutputStream(bytes.size)
        image.write(bytes, 0, 12)
        var position = 12
        var canvas: Pair<Int, Int>? = null
        var alpha = false
        var alphaFlag = false
        var rawAlpha: IntRange? = null
        var pixels = false
        while (position <= bytes.size - 8) {
            val kind = String(bytes, position, 4, Charsets.US_ASCII)
            val length = buffer.getInt(position + 4)
            if (length !in 0..(bytes.size - position - 8)) invalidPhoto()
            val padded = length + (length and 1)
            if (padded > bytes.size - position - 8) invalidPhoto()
            val data = position + 8
            when (kind) {
                "ANIM", "ANMF" -> invalidPhoto()
                "VP8X" -> {
                    if (position != 12 || length != 10 || (bytes[data].toInt() and 2) != 0) invalidPhoto()
                    canvas = (uint24(bytes, data + 4) + 1) to (uint24(bytes, data + 7) + 1)
                    checkDimensions(canvas.first, canvas.second)
                    alphaFlag = (bytes[data].toInt() and 0x10) != 0
                    val header = bytes.copyOfRange(position, data + length)
                    header[8] = (header[8].toInt() and 0x10).toByte()
                    image.write(header)
                }
                "ALPH" -> {
                    if (canvas == null || pixels || alpha || !alphaFlag) invalidPhoto()
                    if (isRawAlpha(bytes, data, length, canvas)) rawAlpha = image.size() until (image.size() + padded + 8)
                    alpha = true
                    image.write(bytes, position, padded + 8)
                }
                "VP8 ", "VP8L" -> {
                    if (pixels || (alpha && kind != "VP8 ")) invalidPhoto()
                    if (kind == "VP8 " && alpha != alphaFlag) invalidPhoto()
                    val (width, height) = webpDimensions(buffer, kind, data, length)
                    checkDimensions(width, height)
                    if (canvas != null && canvas != (width to height)) invalidPhoto()
                    pixels = true
                    image.write(bytes, position, padded + 8)
                }
            }
            position = data + padded
        }
        if (!pixels || position != bytes.size) invalidPhoto()
        val sanitized = resizeRiff(image.toByteArray())
        val raw = rawAlpha ?: return InspectedPhoto(sanitized)
        val colorOnly = sanitized.copyOfRange(0, raw.first) + sanitized.copyOfRange(raw.last + 1, sanitized.size)
        colorOnly[20] = 0
        return InspectedPhoto(sanitized, resizeRiff(colorOnly))
    }

    /** 비압축 알파는 허용된 플래그와 픽셀마다 정확히 한 바이트가 있는지 직접 검증한다. */
    private fun isRawAlpha(bytes: ByteArray, at: Int, length: Int, canvas: Pair<Int, Int>): Boolean {
        if (length < 2) invalidPhoto()
        val flags = bytes[at].toInt() and 255
        val compression = flags and 3
        if (flags ushr 4 > 1 || compression > 1) invalidPhoto()
        if (compression == 1) return false
        if (length - 1 != canvas.first * canvas.second) invalidPhoto()
        return true
    }

    /** 청크를 변경한 RIFF의 바이트 길이를 다시 기록한다. */
    private fun resizeRiff(bytes: ByteArray): ByteArray {
        ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).putInt(4, bytes.size - 8)
        return bytes
    }

    /** WebP 기저 이미지의 치수를 읽어 확장 헤더의 캔버스와 대조한다. */
    private fun webpDimensions(buffer: ByteBuffer, kind: String, at: Int, length: Int): Pair<Int, Int> {
        if (kind == "VP8L") {
            if (length < 5 || buffer.get(at).toInt() != 0x2f) invalidPhoto()
            val header = buffer.getInt(at + 1)
            if ((header ushr 29) != 0) invalidPhoto()
            return ((header and 0x3fff) + 1) to (((header ushr 14) and 0x3fff) + 1)
        }
        if (length < 10 || uint24(buffer.array(), at + 3) != 0x2a019d) invalidPhoto()
        return (buffer.getShort(at + 6).toInt() and 0x3fff) to (buffer.getShort(at + 8).toInt() and 0x3fff)
    }

    /** RIFF의 세 바이트 정수를 little endian 값으로 읽는다. */
    private fun uint24(bytes: ByteArray, at: Int): Int = (bytes[at].toInt() and 255) or ((bytes[at + 1].toInt() and 255) shl 8) or ((bytes[at + 2].toInt() and 255) shl 16)

    /** 픽셀을 할당하기 전에 각 변과 전체 픽셀 수를 제한한다. */
    private fun checkDimensions(width: Int, height: Int) {
        if (width !in 1..8192 || height !in 1..8192 || width.toLong() * height > 16000000) invalidPhoto()
    }

    /** 형식과 치수를 선검사하고 실제로 표시 가능한 픽셀을 디코드한다. */
    private fun decode(bytes: ByteArray, declared: AssetPreparationInput.File, recovering: Boolean): BufferedImage = imageOperation {
        MemoryCacheImageInputStream(ByteArrayInputStream(bytes)).use { input ->
            val reader = ImageIO.getImageReaders(input).asSequence().firstOrNull() ?: invalidPhoto()
            try {
                val actual = reader.formatName.lowercase()
                val mime = "image/" + if (actual == "jpg") "jpeg" else actual
                reader.setInput(input, true, true)
                val width = reader.getWidth(0)
                val height = reader.getHeight(0)
                checkDimensions(width, height)
                if (mime != declared.mimeType || width.toLong() != declared.width || height.toLong() != declared.height) {
                    throw LocalPhotoFailure(if (recovering) "RECOVERY_BYTES_MISMATCH" else "FILE_INVALID")
                }
                var warned = false
                reader.addIIOReadWarningListener { _, _ -> warned = true }
                val image = reader.read(0) ?: invalidPhoto()
                if (warned || image.width != width || image.height != height) invalidPhoto()
                image
            } finally {
                reader.dispose()
            }
        }
    }

    /** JPEG와 PNG는 디코드 픽셀만 기록하여 입력의 EXIF와 위치정보를 제거한다. */
    private fun encode(image: BufferedImage, mime: String): ByteArray = imageOperation {
        val writer = ImageIO.getImageWritersByMIMEType(mime).asSequence().firstOrNull() ?: invalidPhoto()
        try {
            val output = ByteArrayOutputStream()
            BoundedImageOutput(output).use { stream ->
                writer.output = stream
                writer.write(null, IIOImage(image, null, null), writer.defaultWriteParam)
            }
            output.toByteArray().also { if (it.isEmpty()) invalidPhoto() }
        } finally {
            writer.dispose()
        }
    }

    /** 읽기와 쓰기에서 발생한 입력 오류의 상세 원문을 폐기한다. */
    private fun <T> imageOperation(action: () -> T): T = try {
        action()
    } catch (failure: LocalPhotoFailure) {
        throw failure
    } catch (_: IOException) {
        invalidPhoto()
    } catch (_: RuntimeException) {
        invalidPhoto()
    }

    /** 이미지를 읽을 때 실제 바이트에서 해시를 다시 계산한다. */
    private fun hash(bytes: ByteArray): ByteArray = MessageDigest.getInstance("SHA-256").digest(bytes)
}

/** 변환 과정의 메모리 버퍼에도 최종 사진 크기 상한을 적용한다. */
private class BoundedImageOutput(target: ByteArrayOutputStream) : MemoryCacheImageOutputStream(target) {
    /** 한 바이트를 기록하기 전 최종 크기 상한을 확인한다. */
    override fun write(value: Int) {
        if (streamPosition >= LOCAL_PHOTO_BYTES) invalidPhoto()
        super.write(value)
    }

    /** 배열을 기록하기 전 최종 크기 상한을 확인한다. */
    override fun write(bytes: ByteArray, offset: Int, length: Int) {
        if (streamPosition + length > LOCAL_PHOTO_BYTES) invalidPhoto()
        super.write(bytes, offset, length)
    }
}

/** 파일 데이터나 디코더 원문이 없는 검증 실패를 생성한다. */
private fun invalidPhoto(): Nothing = throw LocalPhotoFailure("FILE_INVALID")
