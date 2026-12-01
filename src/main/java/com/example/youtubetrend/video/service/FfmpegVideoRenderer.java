package com.example.youtubetrend.video.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import java.nio.file.*;
import java.util.*;

@Component
public class FfmpegVideoRenderer implements VideoRenderer {
    private final String executable;
    public FfmpegVideoRenderer(@Value("${app.video.ffmpeg-path:ffmpeg}") String executable){this.executable=executable;}

    @Override public void render(List<VideoClip> clips,Path voiceover,String aspectRatio,Path output) throws Exception {
        if(clips.isEmpty()) throw new IllegalArgumentException("No approved visual assets are available");
        int width="9:16".equals(aspectRatio)?1080:1920, height="9:16".equals(aspectRatio)?1920:1080;
        Path work=Files.createTempDirectory(output.getParent(),"render-");
        try {
            List<Path> rendered=new ArrayList<>();
            for(VideoClip clip:clips){
                Path target=work.resolve(String.format("%04d.mp4",clip.sequence()));
                List<String> cmd=new ArrayList<>(List.of(executable,"-y"));
                if(clip.video()) cmd.addAll(List.of("-stream_loop","-1","-i",clip.source().toString()));
                else cmd.addAll(List.of("-loop","1","-framerate","30","-i",clip.source().toString()));
                cmd.addAll(List.of("-t",String.valueOf(clip.durationSeconds()),"-vf",
                    "scale="+width+":"+height+":force_original_aspect_ratio=increase,crop="+width+":"+height+",setsar=1,fps=30",
                    "-an","-c:v","libx264","-preset","veryfast","-pix_fmt","yuv420p","-movflags","+faststart",target.toString()));
                execute(cmd,work);
                rendered.add(target);
            }
            Path concat=work.resolve("concat.txt");
            StringBuilder list=new StringBuilder();
            for(Path clip:rendered) list.append("file '").append(clip.toAbsolutePath().toString().replace("'","'\\''")).append("'\n");
            Files.writeString(concat,list);
            List<String> cmd=new ArrayList<>(List.of(executable,"-y","-f","concat","-safe","0","-i",concat.toString()));
            if(voiceover!=null) cmd.addAll(List.of("-i",voiceover.toString(),"-map","0:v:0","-map","1:a:0","-af","apad","-t",
                String.valueOf(clips.stream().mapToInt(VideoClip::durationSeconds).sum()),"-c:v","copy","-c:a","aac","-b:a","192k"));
            else cmd.addAll(List.of("-c","copy"));
            cmd.addAll(List.of("-movflags","+faststart",output.toString()));
            execute(cmd,work);
        } finally {
            try(var paths=Files.walk(work)){paths.sorted(Comparator.reverseOrder()).forEach(p->{try{Files.deleteIfExists(p);}catch(Exception ignored){}});}
        }
    }

    private void execute(List<String> command,Path work) throws Exception {
        Path log=work.resolve("ffmpeg.log");
        Process process=new ProcessBuilder(command).redirectErrorStream(true).redirectOutput(log.toFile()).start();
        if(!process.waitFor(30,java.util.concurrent.TimeUnit.MINUTES)){process.destroyForcibly();throw new IllegalStateException("FFmpeg render timed out");}
        if(process.exitValue()!=0) throw new IllegalStateException("FFmpeg failed: "+Files.readString(log));
    }
}
