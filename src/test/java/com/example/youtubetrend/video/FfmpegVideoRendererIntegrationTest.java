package com.example.youtubetrend.video;

import com.example.youtubetrend.video.service.FfmpegVideoRenderer;
import com.example.youtubetrend.video.service.VideoClip;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class FfmpegVideoRendererIntegrationTest {
    @TempDir
    Path tempDir;

    private final String ffmpeg = System.getenv().getOrDefault("FFMPEG_BIN", "ffmpeg");
    private final String ffprobe = System.getenv().getOrDefault("FFPROBE_BIN", "ffprobe");

    @Test
    void rendersRealPortraitMp4WithH264AndAacAudio() throws Exception {
        Path image = tempDir.resolve("fixture.png");
        Path voiceover = tempDir.resolve("voiceover.wav");
        Path output = tempDir.resolve("rendered.mp4");

        run(List.of(ffmpeg, "-y", "-f", "lavfi", "-i", "color=c=blue:s=160x90:d=1",
            "-frames:v", "1", image.toString()));
        run(List.of(ffmpeg, "-y", "-f", "lavfi", "-i", "sine=frequency=440:duration=2",
            "-c:a", "pcm_s16le", voiceover.toString()));

        FfmpegVideoRenderer renderer = new FfmpegVideoRenderer(ffmpeg);
        renderer.render(List.of(new VideoClip(1, image, false, 2)), voiceover, "9:16", output);

        assertTrue(Files.isRegularFile(output), "FFmpeg did not create the output file");
        assertTrue(Files.size(output) > 1_000, "Rendered MP4 is unexpectedly small");

        String probe = run(List.of(ffprobe, "-v", "error", "-show_entries",
            "stream=codec_type,codec_name,width,height,r_frame_rate:format=duration",
            "-of", "default=noprint_wrappers=1", output.toString()));

        assertTrue(probe.contains("codec_name=h264"), "Expected H.264 video stream: " + probe);
        assertTrue(probe.contains("codec_name=aac"), "Expected AAC audio stream: " + probe);
        assertTrue(probe.contains("width=1080"), "Expected portrait width 1080: " + probe);
        assertTrue(probe.contains("height=1920"), "Expected portrait height 1920: " + probe);
        assertTrue(probe.contains("r_frame_rate=30/1"), "Expected 30 FPS: " + probe);

        double duration = probe.lines()
            .filter(line -> line.startsWith("duration="))
            .map(line -> Double.parseDouble(line.substring("duration=".length())))
            .findFirst()
            .orElseThrow(() -> new AssertionError("ffprobe did not report media duration: " + probe));
        assertTrue(duration >= 1.9 && duration <= 2.2,
            "Expected approximately 2 seconds, got " + duration);
    }


    @Test
    void combinesRealVideoAndImageClipsIntoLandscapeMp4WithoutVoiceover() throws Exception {
        Path sourceVideo = tempDir.resolve("source.mp4");
        Path image = tempDir.resolve("fixture.png");
        Path output = tempDir.resolve("landscape.mp4");

        run(List.of(ffmpeg, "-y", "-f", "lavfi", "-i",
            "testsrc=size=160x90:rate=30:duration=1", "-an", "-c:v", "libx264",
            "-pix_fmt", "yuv420p", sourceVideo.toString()));
        run(List.of(ffmpeg, "-y", "-f", "lavfi", "-i", "color=c=red:s=160x90:d=1",
            "-frames:v", "1", image.toString()));

        FfmpegVideoRenderer renderer = new FfmpegVideoRenderer(ffmpeg);
        renderer.render(List.of(
            new VideoClip(1, sourceVideo, true, 1),
            new VideoClip(2, image, false, 1)
        ), null, "16:9", output);

        assertTrue(Files.isRegularFile(output), "FFmpeg did not create the output file");
        assertTrue(Files.size(output) > 1_000, "Rendered MP4 is unexpectedly small");

        String probe = run(List.of(ffprobe, "-v", "error", "-show_entries",
            "stream=codec_type,codec_name,width,height,r_frame_rate:format=duration",
            "-of", "default=noprint_wrappers=1", output.toString()));

        assertTrue(probe.contains("codec_name=h264"), "Expected H.264 video stream: " + probe);
        assertTrue(probe.contains("width=1920"), "Expected landscape width 1920: " + probe);
        assertTrue(probe.contains("height=1080"), "Expected landscape height 1080: " + probe);
        assertFalse(probe.contains("codec_type=audio"), "Unexpected audio stream: " + probe);

        double duration = probe.lines()
            .filter(line -> line.startsWith("duration="))
            .map(line -> Double.parseDouble(line.substring("duration=".length())))
            .findFirst()
            .orElseThrow(() -> new AssertionError("ffprobe did not report media duration: " + probe));
        assertTrue(duration >= 1.9 && duration <= 2.2,
            "Expected approximately 2 seconds from two clips, got " + duration);
    }

    @Test
    void rejectsEmptyClipListBeforeStartingFfmpeg() {
        FfmpegVideoRenderer renderer = new FfmpegVideoRenderer(ffmpeg);
        Path output = tempDir.resolve("must-not-exist.mp4");

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
            () -> renderer.render(List.of(), null, "16:9", output));

        assertEquals("No approved visual assets are available", error.getMessage());
        assertFalse(Files.exists(output));
    }

    @Test
    void reportsFfmpegFailureForMissingInput() {
        FfmpegVideoRenderer renderer = new FfmpegVideoRenderer(ffmpeg);
        Path missing = tempDir.resolve("missing.png");
        Path output = tempDir.resolve("failed.mp4");

        IllegalStateException error = assertThrows(IllegalStateException.class,
            () -> renderer.render(List.of(new VideoClip(1, missing, false, 1)), null, "16:9", output));

        assertTrue(error.getMessage().contains("FFmpeg failed"), error.getMessage());
        assertFalse(Files.exists(output));
    }

    private String run(List<String> command) throws Exception {
        Process process = new ProcessBuilder(command)
            .redirectErrorStream(true)
            .start();
        boolean finished = process.waitFor(2, TimeUnit.MINUTES);
        if (!finished) {
            process.destroyForcibly();
            fail("Command timed out: " + String.join(" ", command));
        }
        String output = new String(process.getInputStream().readAllBytes());
        assertEquals(0, process.exitValue(),
            () -> "Command failed: " + String.join(" ", command) + "\n" + output);
        return output;
    }
}
