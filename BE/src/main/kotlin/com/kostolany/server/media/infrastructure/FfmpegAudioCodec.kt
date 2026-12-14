package com.kostolany.server.media.infrastructure

import com.kostolany.server.assets.application.PRIVATE_AUDIO_BYTES
import com.kostolany.server.media.application.AudioCodec
import com.kostolany.server.media.application.InvalidAudio
import com.kostolany.server.media.application.VerifiedAudio
import org.springframework.core.env.Environment
import org.springframework.stereotype.Component
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

/** 파일 명령을 고정 인자로 실행하여 MP3를 실제 디코딩하고 순서대로 다시 인코딩한다. */
@Component
internal class FfmpegAudioCodec(environment: Environment) : AudioCodec {
    private val executable = environment.getProperty("app.media.ffmpeg-path")?.let(Path::of)
    private val sampleRate = 24000
    private val maxPcm = 128L * 1024 * 1024
    override val configured = executable != null && executable.isAbsolute && Files.isRegularFile(executable) && Files.isExecutable(executable)

    /** 정규 PCM의 샘플 수로 실제 길이를 확인하고 원래 MPEG 바이트를 해시한다. */
    override fun inspect(bytes: ByteArray): VerifiedAudio = inWorkspace { root ->
        val pcm = decode(root, bytes, maxPcm)
        val milliseconds = Files.size(pcm) * 1000 / (2 * sampleRate)
        if (milliseconds <= 0) throw InvalidAudio()
        VerifiedAudio(milliseconds, bytes.size.toLong(), MessageDigest.getInstance("SHA-256").digest(bytes))
    }

    /** MP3 파일의 바이트를 이어 붙이지 않고 동일 PCM 시간축에서 합친다. */
    override fun assemble(parts: Sequence<ByteArray>): ByteArray = inWorkspace { root ->
        val joined = root.resolve("joined.pcm")
        Files.newOutputStream(joined).use { output ->
            var written = 0L
            for (part in parts) {
                val pcm = decode(root, part, maxPcm - written)
                written += Files.copy(pcm, output)
                if (written > maxPcm) throw InvalidAudio()
            }
            if (written == 0L) throw InvalidAudio()
        }
        val rendered = root.resolve("complete.mp3")
        run(
            root, "-f", "s16le", "-ar", sampleRate.toString(), "-ac", "1", "-i", joined.toString(),
            "-codec:a", "libmp3lame", "-b:a", "64k", "-map_metadata", "-1", "-fs", (PRIVATE_AUDIO_BYTES + 1).toString(), rendered.toString(),
        )
        if (Files.size(rendered) !in 1..PRIVATE_AUDIO_BYTES.toLong()) throw InvalidAudio()
        Files.readAllBytes(rendered)
    }

    /** MPEG demuxer 이외의 네트워크·목록 입력을 열지 않고 한도까지 디코딩한다. */
    private fun decode(root: Path, bytes: ByteArray, limit: Long): Path {
        if (limit < 2 || bytes.size !in 1..PRIVATE_AUDIO_BYTES) throw InvalidAudio()
        val input = root.resolve("input.mp3")
        val pcm = root.resolve("part.pcm")
        Files.deleteIfExists(pcm)
        Files.write(input, bytes)
        run(
            root, "-f", "mp3", "-i", input.toString(), "-map", "0:a:0", "-ar", sampleRate.toString(), "-ac", "1",
            "-f", "s16le", "-fs", (limit + 1).toString(), pcm.toString(),
        )
        val size = Files.size(pcm)
        if (size !in 2..limit || size % 2 != 0L) throw InvalidAudio()
        return pcm
    }

    /** 정해진 실행 파일만 쓰고 제한 시간을 넘긴 자식 프로세스를 제거한다. */
    private fun run(root: Path, vararg args: String) {
        if (!configured) throw InvalidAudio()
        val command = listOf(
            checkNotNull(executable).toString(), "-nostdin", "-hide_banner", "-loglevel", "error", "-xerror",
            "-threads", "1", "-filter_threads", "1", "-protocol_whitelist", "file",
        ) + args
        val process = ProcessBuilder(command).directory(root.toFile()).redirectOutput(ProcessBuilder.Redirect.DISCARD)
            .redirectError(ProcessBuilder.Redirect.DISCARD).start()
        try {
            if (!process.waitFor(15, TimeUnit.SECONDS) || process.exitValue() != 0) throw InvalidAudio()
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
            throw InvalidAudio()
        } finally {
            if (process.isAlive) {
                process.destroyForcibly()
                try {
                    process.waitFor(2, TimeUnit.SECONDS)
                } catch (_: InterruptedException) {
                    Thread.currentThread().interrupt()
                }
            }
        }
    }

    /** 작업마다 독립 임시 디렉터리를 만들고 실패해도 파일을 정리한다. */
    private fun <T> inWorkspace(operation: (Path) -> T): T = try {
        val root = Files.createTempDirectory("kostolany-audio-")
        try {
            operation(root)
        } finally {
            Files.list(root).use { files -> files.forEach { Files.deleteIfExists(it) } }
            Files.deleteIfExists(root)
        }
    } catch (_: IOException) {
        throw InvalidAudio()
    }
}
