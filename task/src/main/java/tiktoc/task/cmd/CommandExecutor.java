package tiktoc.task.cmd;

import lombok.extern.slf4j.Slf4j;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.*;
import java.util.function.Consumer;

/**
 * ffmpeg执行工具类
 *
 * @author huangqiang
 */
@Slf4j
public class CommandExecutor {

    private static final ExecutorService STREAM_READ_EXECUTOR = Executors.newCachedThreadPool(r -> {
        Thread t = Executors.defaultThreadFactory().newThread(r);
        t.setDaemon(true);
        return t;
    });

    private CommandExecutor() {

    }

    /**
     * 执行命令
     */
    public static CommandResult executeCommand(File workingDir, List<String> command, long timeoutSeconds) {
        if (command == null || command.isEmpty()) {
            return new CommandResult(-1, "", "Command list cannot be null or empty.", false);
        }

        Process process = null;
        StringBuilder output = new StringBuilder();
        StringBuilder error = new StringBuilder();
        boolean timedOut = false;
        int exitCode = -1;
        try {
            String commandLine = String.join(" ", command);
            log.info("Executing command: {}", commandLine);
            ProcessBuilder processBuilder = new ProcessBuilder(command);
            // 不合并错误流到标准输出流，以便区分
            processBuilder.redirectErrorStream(false);
            if (workingDir != null) {
                processBuilder.directory(workingDir);
            }
            process = processBuilder.start();
            // 异步读取标准输出和错误流，防止缓冲区填满导致阻塞
            Future<?> outputFuture = STREAM_READ_EXECUTOR.submit(
                    new StreamGobbler(process.getInputStream(), output::append));
            Future<?> errorFuture = STREAM_READ_EXECUTOR.submit(
                    new StreamGobbler(process.getErrorStream(), error::append));

            // 等待进程完成或超时
            if (!process.waitFor(timeoutSeconds, TimeUnit.SECONDS)) {
                timedOut = true;
                process.destroyForcibly();
                log.error("Command timed out after {} seconds: {}", timeoutSeconds, commandLine);
                waitForStreamReaders(outputFuture, errorFuture, 1);
                return new CommandResult(-1, output.toString(), error.toString(), true);
            }

            // 进程正常结束
            exitCode = process.exitValue();
            waitForStreamReaders(outputFuture, errorFuture, 5);

        } catch (IOException e) {
            log.error("IO Error executing command:{}-{} ", String.join(" ", command), e.getMessage());
            error.append("\nIO Error: ").append(e.getMessage());
        } catch (InterruptedException e) {
            log.error("Command execution interrupted: {}-{}", String.join(" ", command), e.getMessage());
            Thread.currentThread().interrupt(); // 重置中断状态
            error.append("\nInterrupted Error: ").append(e.getMessage());
        } finally {
            // 确保进程被销毁
            if (process != null && process.isAlive()) {
                process.destroyForcibly();
                log.error("Process forcibly destroyed in finally block.");
            }
        }

        // 返回包含详细信息的结果对象
        return new CommandResult(exitCode, output.toString(), error.toString(), timedOut);
    }

    /**
     * 等待流读取器完成
     */
    private static void waitForStreamReaders(Future<?> outputFuture, Future<?> errorFuture, long waitSeconds) {
        try {
            outputFuture.get(waitSeconds, TimeUnit.SECONDS);
        } catch (TimeoutException e) {
            log.error("Timeout waiting for output stream reader to finish.");
            outputFuture.cancel(true);
        } catch (ExecutionException | InterruptedException e) {
            log.error("Error waiting for output stream reader: {}", e.getMessage());
            if (e instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
        }

        try {
            errorFuture.get(waitSeconds, TimeUnit.SECONDS);
        } catch (TimeoutException e) {
            log.error("Timeout waiting for error stream reader to finish.");
            errorFuture.cancel(true);
        } catch (ExecutionException | InterruptedException e) {
            log.error("Error waiting for error stream reader: {}", e.getMessage());
            if (e instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
        }
    }

    public static void shutdownExecutor() {
        STREAM_READ_EXECUTOR.shutdown();
        try {
            if (!STREAM_READ_EXECUTOR.awaitTermination(5, TimeUnit.SECONDS)) {
                STREAM_READ_EXECUTOR.shutdownNow();
                if (!STREAM_READ_EXECUTOR.awaitTermination(5, TimeUnit.SECONDS)) {
                    log.error("Stream reader pool did not terminate");
                }
            }
            log.info("Command executor stream reader pool shut down.");
        } catch (InterruptedException ie) {
            STREAM_READ_EXECUTOR.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }

    private record StreamGobbler(InputStream inputStream, Consumer<String> consumer) implements Runnable {

        @Override
        public void run() {
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(inputStream, StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    consumer.accept(line + System.lineSeparator());
                }
            } catch (IOException e) {
                log.error("Error reading stream:{} ", e.getMessage());
                consumer.accept("Stream Reading Error: " + e.getMessage() + System.lineSeparator());
            }
        }
    }
}
