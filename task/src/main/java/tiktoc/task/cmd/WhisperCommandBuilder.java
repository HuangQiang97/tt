package tiktoc.task.cmd;

import lombok.Data;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Whisper 命令构建器：用于构建调用 whisper 生成 SRT 字幕的命令
 */
@Data
public class WhisperCommandBuilder {

    public static final String DEFAULT_EXECUTABLE = "whisper.exe";
    public static final String DEFAULT_MODEL = "ggml-tiny.bin";


    private final List<String> parts;
    private String executablePath;
    private String modelPath;
    private String inputFile;
    private String outputBasePath;

    public WhisperCommandBuilder() {
        this(DEFAULT_EXECUTABLE);
    }

    public WhisperCommandBuilder(String executablePath) {
        if (executablePath == null || executablePath.isBlank()) {
            throw new IllegalArgumentException("whisper executable path cannot be null or blank");
        }
        this.executablePath = executablePath;
        this.modelPath = DEFAULT_MODEL;
        this.parts = new ArrayList<>();
        this.parts.add(executablePath);
    }

    public static WhisperCommandBuilder quickSrt(String exePath, String modelPath, String audioAbsPath, String srtAbsPath) {
        return new WhisperCommandBuilder(exePath)
                .threads(4)
                .detectLanguage()
                .model(modelPath)
                .input(audioAbsPath)
                .outputSrtFile(srtAbsPath)
                .outputSrt();
    }

    private WhisperCommandBuilder add(String arg) {
        Objects.requireNonNull(arg);
        this.parts.add(arg);
        return this;
    }

    private WhisperCommandBuilder add(String k, String v) {
        Objects.requireNonNull(k);
        Objects.requireNonNull(v);
        this.parts.add(k);
        this.parts.add(v);
        return this;
    }

    // 常用参数
    public WhisperCommandBuilder threads(int n) {
        if (n <= 0) throw new IllegalArgumentException("threads>0");
        return add("-t", String.valueOf(n));
    }

    public WhisperCommandBuilder processors(int n) {
        if (n <= 0) throw new IllegalArgumentException("processors>0");
        return add("-p", String.valueOf(n));
    }

    public WhisperCommandBuilder language(String lang) {
        return add("-l", lang);
    }

    public WhisperCommandBuilder detectLanguage() {
        return add("--detect-language");
    }

    public WhisperCommandBuilder translate() {
        return add("--translate");
    }

    public WhisperCommandBuilder noPrints() {
        return add("--no-prints");
    }

    public WhisperCommandBuilder outputSrt() {
        return add("--output-srt");
    }

    public WhisperCommandBuilder model(String modelPath) {
        this.modelPath = Objects.requireNonNull(modelPath);
        return add("-m", modelPath);
    }

    public WhisperCommandBuilder input(String audioFilePath) {
        this.inputFile = Objects.requireNonNull(audioFilePath);
        return add("-f", audioFilePath);
    }

    public WhisperCommandBuilder outputBase(String basePathNoExt) {
        this.outputBasePath = Objects.requireNonNull(basePathNoExt);
        return add("-of", basePathNoExt);
    }

    public WhisperCommandBuilder maxContext(int n) {
        return add("-mc", String.valueOf(n));
    }

    public WhisperCommandBuilder maxLen(int len) {
        return add("-ml", String.valueOf(len));
    }

    public WhisperCommandBuilder beamSize(int n) {
        return add("-bs", String.valueOf(n));
    }

    public WhisperCommandBuilder bestOf(int n) {
        return add("-bo", String.valueOf(n));
    }

    public WhisperCommandBuilder temperature(double t) {
        return add("-tp", String.valueOf(t));
    }

    public WhisperCommandBuilder splitOnWord() {
        return add("--split-on-word");
    }

    /**
     * 直接传入期望的字幕文件绝对路径
     */
    public WhisperCommandBuilder outputSrtFile(String srtPath) {
        Objects.requireNonNull(srtPath, "srtPath cannot be null");
        String base = srtPath;
        if (base.endsWith(File.separator)) {
            throw new IllegalArgumentException("srtPath looks like a directory: " + srtPath);
        }
        int dot = base.lastIndexOf('.');
        if (dot > 0) {
            String ext = base.substring(dot + 1).toLowerCase();
            if (ext.equals("srt") || ext.equals("vtt") || ext.equals("txt") || ext.equals("lrc")) {
                base = base.substring(0, dot);
            }
        }
        return outputBase(base);
    }

    /**
     * 构建命令：若未显式设置 outputBase 则使用 输入文件所在目录 + 输入文件名(去扩展)
     */
    public List<String> build() {
        if (this.inputFile == null) throw new IllegalStateException("input audio file not set. call input(path)");
        if (this.outputBasePath == null) {
            File in = new File(this.inputFile);
            String name = in.getName();
            int dot = name.lastIndexOf('.');
            if (dot > 0) name = name.substring(0, dot);
            String dir = in.getParent();
            if (dir == null || dir.isBlank()) dir = new File(".").getAbsolutePath();
            this.outputBasePath = dir + File.separator + name;
            this.parts.add("-of");
            this.parts.add(this.outputBasePath);
        }
        boolean hasModel = false;
        for (String part : parts) {
            if ("-m".equals(part)) {
                hasModel = true;
                break;
            }
        }
        if (!hasModel) {
            parts.add("-m");
            parts.add(this.modelPath);
        }
        if (!parts.contains("--output-srt") && !parts.contains("-osrt")) {
            parts.add("--output-srt");
        }
        return List.copyOf(parts);
    }

    @Override
    public String toString() {
        return String.join(" ", parts);
    }
}
