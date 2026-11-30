package org.maslowis.spring.ai.harness.demo;

public class TargetPractice {
    /**
     * Имя пакета по пути к исходнику.
     *
     * <p>{@code "src/main/java/com/harness/agent/Agent.java"} → {@code "com.harness.agent"}
     *
     * @param sourcePath путь к java-файлу от корня проекта, через прямые слэши
     * @return имя пакета через точки
     */
    public static SourceLocation packageOf(String sourcePath) {
        String className = sourcePath.substring(sourcePath.lastIndexOf('/') + 1, sourcePath.length() - 4);
        String packageName = sourcePath.substring(0, sourcePath.lastIndexOf('/'));
        return new SourceLocation(packageName, className);
    }
}
