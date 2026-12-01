package org.maslowis.spring.ai.harness.tool;

import org.springframework.ai.util.JsonHelper;
import org.springframework.ai.util.json.schema.JsonSchemaGenerator;

public abstract class LLMToolBase<I> implements LLMTool<I> {

    protected final JsonHelper json = new JsonHelper();

    @Override
    public String printInput(I input) {
        if (input == null) {
            return "";
        }
        return json.toJson(input);
    }

    @Override
    public String inputSchema() {
        return JsonSchemaGenerator.generateForType(inputType());
    }

    /**
     * If path is not set, we search from the project root.
     */
    protected static String getPath(Pathable input) {
        return input.path() == null ? "." : input.path();
    }

    protected interface Pathable {
        String path();
    }
}
