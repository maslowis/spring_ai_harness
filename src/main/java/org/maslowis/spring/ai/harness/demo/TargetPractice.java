package org.maslowis.spring.ai.harness.demo;

public class TargetPractice {
    /**
     * Package name from the source file path.
     *
     * <p>{@code "src/main/java/com/harness/agent/Agent.java"} → {@code "com.harness.agent"}
     *
     * @param sourcePath path to a java file from the project root, using forward slashes
     * @return dot-separated package name
     */
    public static SourceLocation packageOf(String sourcePath) {
        String className = sourcePath.substring(sourcePath.lastIndexOf('/') + 1, sourcePath.length() - 4);
        String packageName = sourcePath.substring(0, sourcePath.lastIndexOf('/'));
        return new SourceLocation(packageName, className);
    }
}
