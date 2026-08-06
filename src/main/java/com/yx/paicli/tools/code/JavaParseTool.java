package com.yx.paicli.tools.code;

import com.github.javaparser.StaticJavaParser;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.ImportDeclaration;
import com.github.javaparser.ast.body.ClassOrInterfaceDeclaration;
import com.github.javaparser.ast.body.FieldDeclaration;
import com.github.javaparser.ast.body.MethodDeclaration;
import com.yx.paicli.tools.Tool;
import com.yx.paicli.tools.ToolParameter;
import com.yx.paicli.tools.ToolResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

/**
 * Java 源码解析工具，基于 JavaParser 分析 Java 源代码文件。
 * <p>
 * 支持提取包名、类名、方法签名、字段信息和 import 依赖。
 * </p>
 */
@Component
public class JavaParseTool implements Tool {

    private static final Logger log = LoggerFactory.getLogger(JavaParseTool.class);

    @Override
    public String getName() {
        return "java_parse";
    }

    @Override
    public String getDescription() {
        return "解析 Java 源代码文件，提取包名、类名、方法签名、字段和 import 依赖等结构化信息。";
    }

    @Override
    public List<ToolParameter> getParameters() {
        return List.of(
                ToolParameter.string("filePath", true, "要解析的 Java 源文件路径")
        );
    }

    @Override
    public ToolResult execute(Map<String, Object> args) {
        String filePath = (String) args.get("filePath");

        if (filePath == null || filePath.isBlank()) {
            return ToolResult.error("参数 filePath 不能为空");
        }

        Path path = Path.of(filePath);
        if (!Files.exists(path)) {
            return ToolResult.error("文件不存在: " + filePath);
        }

        try {
            String source = Files.readString(path);
            CompilationUnit cu = StaticJavaParser.parse(source);

            StringBuilder sb = new StringBuilder();

            // 文件路径
            sb.append("文件: ").append(path.getFileName()).append("\n\n");

            // 包名
            cu.getPackageDeclaration().ifPresentOrElse(
                    pd -> sb.append("包名: ").append(pd.getNameAsString()).append("\n\n"),
                    () -> sb.append("包名: (默认包)\n\n")
            );

            // Import 依赖
            List<ImportDeclaration> imports = cu.findAll(ImportDeclaration.class);
            if (!imports.isEmpty()) {
                sb.append("导入依赖 (").append(imports.size()).append(" 个):\n");
                for (ImportDeclaration imp : imports) {
                    sb.append("  import ").append(imp.getNameAsString());
                    if (imp.isStatic()) sb.append(" (static)");
                    if (imp.isAsterisk()) sb.append(" (wildcard)");
                    sb.append("\n");
                }
                sb.append("\n");
            }

            // 类信息
            List<ClassOrInterfaceDeclaration> types = cu.findAll(ClassOrInterfaceDeclaration.class);
            for (ClassOrInterfaceDeclaration type : types) {
                String typeKind = type.isInterface() ? "接口" : "类";
                sb.append(typeKind).append(": ").append(type.getNameAsString()).append("\n");

                // 修饰符
                String modifiers = type.getModifiers().toString();
                if (!modifiers.isEmpty()) {
                    sb.append("  修饰符: ").append(modifiers).append("\n");
                }

                // 字段
                List<FieldDeclaration> fields = type.getFields();
                if (!fields.isEmpty()) {
                    sb.append("  字段 (").append(fields.size()).append(" 个):\n");
                    for (FieldDeclaration field : fields) {
                        field.getVariables().forEach(var ->
                                sb.append("    ").append(field.getModifiers()).append(" ")
                                        .append(var.getTypeAsString()).append(" ")
                                        .append(var.getNameAsString()).append(";\n")
                        );
                    }
                }

                // 方法
                List<MethodDeclaration> methods = type.getMethods();
                if (!methods.isEmpty()) {
                    sb.append("  方法 (").append(methods.size()).append(" 个):\n");
                    for (MethodDeclaration method : methods) {
                        sb.append("    ").append(method.getModifiers()).append(" ")
                                .append(method.getTypeAsString()).append(" ")
                                .append(method.getNameAsString()).append("(");
                        method.getParameters().forEach(param -> {
                            sb.append(param.getTypeAsString()).append(" ").append(param.getNameAsString());
                            if (method.getParameters().indexOf(param) < method.getParameters().size() - 1) {
                                sb.append(", ");
                            }
                        });
                        sb.append(")\n");
                    }
                }
                sb.append("\n");
            }

            log.debug("解析 Java 文件成功: {}", filePath);
            return ToolResult.success(sb.toString().stripTrailing());
        } catch (IOException e) {
            log.error("读取文件失败: {}", filePath, e);
            return ToolResult.error("读取文件失败: " + e.getMessage());
        } catch (Exception e) {
            log.error("解析 Java 文件失败: {}", filePath, e);
            return ToolResult.error("解析失败: " + e.getMessage());
        }
    }
}
