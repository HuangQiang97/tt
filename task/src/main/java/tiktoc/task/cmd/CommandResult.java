package tiktoc.task.cmd;

/**
 * 封装命令行执行结果。
 *
 * @author huangqiang
 */

public record CommandResult(int exitCode, String output, String error, boolean timedOut) {

    public boolean sucess() {
        return exitCode == 0;
    }

}