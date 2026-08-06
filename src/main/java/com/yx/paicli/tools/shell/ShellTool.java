package com.yx.paicli.tools.shell;

import com.yx.paicli.tools.Tool;
import com.yx.paicli.tools.ToolParameter;
import com.yx.paicli.tools.ToolResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/**
 * Shell 命令执行工具，在本地系统执行 Bash/Shell 命令。
 * <p>
 * 支持超时控制、工作目录指定和危险命令黑名单检查。
 * Windows 下使用 cmd.exe 执行，Unix 下使用 bash 执行。
 * </p>
 */
@Component
public class ShellTool implements Tool {

    private static final Logger log = LoggerFactory.getLogger(ShellTool.class);
    private static final long DEFAULT_TIMEOUT_SECONDS = 120;

    /** 危险命令黑名单关键字 */
    private static final Set<String> DANGEROUS_PATTERNS = Set.of(
            "rm -rf /",
            "mkfs.",
            "dd if=",
            ":(){ :|:& };:",  // fork bomb
            "shutdown",
            "reboot",
            "format"
    );

    @Override
    public String getName() {
        return "shell_exec";
    }

    @Override
    public String getDescription() {
        return "执行 Shell/Bash 命令并返回标准输出、标准错误和退出码。支持超时和工作目录设置。";
    }

    @Override
    public List<ToolParameter> getParameters() {
        return List.of(
                ToolParameter.string("command", true, "要执行的 shell 命令"),
                ToolParameter.string("workingDir", false, "执行命令的工作目录，默认使用当前进程工作目录"),
                ToolParameter.number("timeoutSeconds", false, "命令超时秒数，默认 " + DEFAULT_TIMEOUT_SECONDS + " 秒")
        );
    }

    @Override
    public ToolResult execute(Map<String, Object> args) {
        String command = (String) args.get("command");
        String workingDir = (String) args.get("workingDir");

        if (command == null || command.isBlank()) {
            return ToolResult.error("参数 command 不能为空");
        }

        // 危险命令检查
        String lowerCmd = command.toLowerCase();
        for (String pattern : DANGEROUS_PATTERNS) {
            if (lowerCmd.contains(pattern)) {
                return ToolResult.error("拒绝执行危险命令，匹配到危险模式: " + pattern);
            }
        }

        long timeoutSeconds = DEFAULT_TIMEOUT_SECONDS;
        Object timeoutArg = args.get("timeoutSeconds");
        if (timeoutArg instanceof Number) {
            timeoutSeconds = ((Number) timeoutArg).intValue();
        }

        try {
            ProcessBuilder pb = buildProcess(command);

            // 设置工作目录
            if (workingDir != null && !workingDir.isBlank()) {
                Path dir = Path.of(workingDir);
                if (!Files.isDirectory(dir)) {
                    return ToolResult.error("工作目录不存在: " + workingDir);
                }
                pb.directory(dir.toFile());
            }

            Process process = pb.start();

            // 读取 stdout 和 stderr
            StringBuilder stdout = new StringBuilder();
            StringBuilder stderr = new StringBuilder();

            try (BufferedReader outReader = new BufferedReader(new InputStreamReader(process.getInputStream()));
                 BufferedReader errReader = new BufferedReader(new InputStreamReader(process.getErrorStream()))) {

                String line;
                while ((line = outReader.readLine()) != null) {
                    stdout.append(line).append("\n");
                }
                while ((line = errReader.readLine()) != null) {
                    stderr.append(line).append("\n");
                }
            }

            // 等待进程结束，带超时
            boolean finished = process.waitFor(timeoutSeconds, TimeUnit.SECONDS);
            if (!finished) {
                process.destroyForcibly();
                return ToolResult.error("命令执行超时（" + timeoutSeconds + " 秒）: " + command);
            }

            int exitCode = process.exitValue();
            StringBuilder result = new StringBuilder();
            if (!stdout.isEmpty()) {
                result.append(stdout.toString().stripTrailing());
            }
            if (!stderr.isEmpty()) {
                if (!result.isEmpty()) {
                    result.append("\n");
                }
                result.append("[stderr]\n").append(stderr.toString().stripTrailing());
            }
            if (exitCode != 0) {
                if (!result.isEmpty()) {
                    result.append("\n");
                }
                result.append("[退出码: ").append(exitCode).append("]");
            }

            log.debug("命令执行完成: {} (exitCode={})", command, exitCode);
            return ToolResult.success(result.toString());
        } catch (Exception e) {
            log.error("命令执行异常: {}", command, e);
            return ToolResult.error("命令执行异常: " + e.getMessage());
        }
    }

    /**
     * 根据操作系统构建 ProcessBuilder。
     */
    private ProcessBuilder buildProcess(String command) {
        String osName = System.getProperty("os.name").toLowerCase();
        if (osName.contains("win")) {
            return new ProcessBuilder("cmd.exe", "/c", command);
        } else {
            return new ProcessBuilder("bash", "-c", command);
        }
    }
}
