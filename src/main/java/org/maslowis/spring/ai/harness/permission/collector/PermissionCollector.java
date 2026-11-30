package org.maslowis.spring.ai.harness.permission.collector;

import org.maslowis.spring.ai.harness.permission.PermissionProperties;
import org.maslowis.spring.ai.harness.permission.entries.PermissionSource;
import org.maslowis.spring.ai.harness.tool.guard.WorkspaceGuard;
import org.yaml.snakeyaml.Yaml;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

abstract class PermissionCollector {

    // Начальные строки из application.yaml; Spring уже связал YAML с этим record.
    protected final PermissionProperties properties;
    // Помогает превратить относительные пути в абсолютные; разрешения сам не решает.
    protected final WorkspaceGuard guard;
    // Пути трёх дополнительных источников: user, project и local.
    protected final Map<PermissionSource, Path> files;

    PermissionCollector(PermissionProperties properties, WorkspaceGuard guard, Map<PermissionSource, Path> files) {
        this.properties = properties;
        this.guard = guard;
        // Фиксируем карту путей, чтобы снаружи её не поменяли после создания брифинга.
        this.files = Map.copyOf(files);
    }

    protected static List<String> strings(Object value) {
        // Отсутствующий allow/ask/deny или список каталогов считаем пустым списком.
        if (value == null) return List.of();
        // В YAML здесь нужен список: строку вместо списка считаем ошибкой настройки.
        if (!(value instanceof List<?> list))
            throw new IllegalArgumentException("ожидался список правил, получено: " + value);
        // Превращаем элементы YAML-списка в строки перед разбором правил.
        return list.stream().map(Object::toString).toList();
    }

    @SuppressWarnings("unchecked")
    protected static Map<String, Object> read(Path file) {
        // Наличие дополнительных файлов необязательно; отсутствующий файл ничего не добавляет.
        if (!Files.exists(file)) return new LinkedHashMap<>();
        // Открываем YAML; try закроет файл и при успешном чтении, и при ошибке.
        try (var input = Files.newBufferedReader(file)) {
            // SnakeYAML превращает содержимое файла в Java-объекты: карту, списки и строки.
            Object value = new Yaml().load(input);
            // Пустой файл YAML не добавляет настроек.
            if (value == null) return new LinkedHashMap<>();
            // Верхний уровень файла должен быть картой с ключами allow/deny/ask/mode.
            if (!(value instanceof Map<?, ?>))
                throw new IllegalArgumentException("настройки должны быть YAML-объектом: " + file);
            // Карта сохраняет остальные настройки, когда дописываем локальное правило.
            return new LinkedHashMap<>((Map<String, Object>) value);
        } catch (IOException e) {
            // Сообщаем, какой файл не удалось прочитать; молча терять его запреты нельзя.
            throw new IllegalStateException("не прочитать настройки " + file, e);
        }
    }
}
