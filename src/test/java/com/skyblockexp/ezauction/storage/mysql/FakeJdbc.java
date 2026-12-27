package com.skyblockexp.ezauction.storage.mysql;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.mockito.MockedStatic;
import org.mockito.invocation.InvocationOnMock;

/** Just enough of JDBC to round-trip the plugin's INSERT, SELECT and DELETE statements in memory. */
public final class FakeJdbc implements AutoCloseable {

    private static final List<String> PREFERENCE_COLUMNS =
            List.of("player_uuid", "notifications_enabled", "display_type_names", "mute_other_chat");
    private static final Pattern TABLE = Pattern.compile("(?:INTO|FROM) `([^`]+)`");
    private static final Pattern COLUMNS = Pattern.compile("INSERT INTO `[^`]+` \\(([^)]*)\\)");
    private static final Pattern WHERE = Pattern.compile("WHERE (\\w+) = \\?");

    public final Map<String, List<Map<String, Object>>> tables = new LinkedHashMap<>();
    /** When set, every connection attempt fails like an unreachable database. */
    public boolean down;
    private final MockedStatic<DriverManager> driverManager;

    public FakeJdbc() {
        driverManager = org.mockito.Mockito.mockStatic(DriverManager.class);
        driverManager.when(() -> DriverManager.getConnection(anyString(), anyString(), anyString()))
                .thenAnswer(call -> {
                    if (down) {
                        throw new SQLException("database is down");
                    }
                    return connection();
                });
    }

    private Connection connection() {
        return mock(Connection.class, call -> switch (call.getMethod().getName()) {
            case "createStatement" -> statement();
            case "prepareStatement" -> prepared(call.getArgument(0));
            default -> defaultValue(call);
        });
    }

    private Statement statement() {
        return mock(Statement.class, call -> {
            if (call.getMethod().getName().equals("executeUpdate")) {
                return execute(call.getArgument(0), new Object[16]);
            }
            return defaultValue(call);
        });
    }

    private PreparedStatement prepared(String sql) {
        Object[] parameters = new Object[16];
        List<Object[]> batch = new ArrayList<>();
        return mock(PreparedStatement.class, call -> {
            String method = call.getMethod().getName();
            if (method.equals("setNull")) {
                parameters[(int) call.getArgument(0) - 1] = null;
                return null;
            }
            if (method.startsWith("set") && call.getArguments().length >= 2) {
                parameters[(int) call.getArgument(0) - 1] = call.getArgument(1);
                return null;
            }
            return switch (method) {
                case "addBatch" -> {
                    batch.add(parameters.clone());
                    yield null;
                }
                case "executeBatch" -> {
                    batch.forEach(row -> execute(sql, row));
                    batch.clear();
                    yield new int[0];
                }
                case "executeUpdate" -> execute(sql, parameters);
                case "executeQuery" -> query(sql, parameters);
                default -> defaultValue(call);
            };
        });
    }

    private int execute(String sql, Object[] parameters) {
        Matcher table = TABLE.matcher(sql);
        if (!table.find()) {
            return 0;
        }
        List<Map<String, Object>> rows = tables.computeIfAbsent(table.group(1), key -> new ArrayList<>());
        if (sql.startsWith("DELETE")) {
            int before = rows.size();
            Matcher where = WHERE.matcher(sql);
            if (where.find()) {
                rows.removeIf(row -> java.util.Objects.equals(row.get(where.group(1)), parameters[0]));
            } else {
                rows.clear();
            }
            return before - rows.size();
        }
        Matcher columns = COLUMNS.matcher(sql);
        List<String> names = columns.find()
                ? Arrays.stream(columns.group(1).split(",")).map(String::trim).toList()
                : PREFERENCE_COLUMNS;
        Map<String, Object> row = new LinkedHashMap<>();
        for (int i = 0; i < names.size(); i++) {
            row.put(names.get(i), parameters[i]);
        }
        if (sql.contains("ON DUPLICATE KEY")) {
            rows.removeIf(existing -> existing.get(names.get(0)).equals(row.get(names.get(0))));
        }
        rows.add(row);
        return 1;
    }

    private ResultSet query(String sql, Object[] parameters) {
        List<Map<String, Object>> rows = new ArrayList<>();
        Matcher table = TABLE.matcher(sql);
        if (table.find()) {
            rows.addAll(tables.getOrDefault(table.group(1), List.of()));
            Matcher where = WHERE.matcher(sql);
            if (where.find()) {
                rows.removeIf(row -> !row.get(where.group(1)).equals(parameters[0]));
            }
        }
        int[] cursor = {-1};
        return mock(ResultSet.class, call -> {
            String method = call.getMethod().getName();
            if (method.equals("next")) {
                return ++cursor[0] < rows.size();
            }
            if (method.startsWith("get") && call.getArguments().length == 1
                    && call.getArgument(0) instanceof String column) {
                Object value = rows.get(cursor[0]).get(column);
                if (value == null) {
                    return defaultValue(call);
                }
                return value;
            }
            return defaultValue(call);
        });
    }

    private static Object defaultValue(InvocationOnMock call) {
        Class<?> type = call.getMethod().getReturnType();
        if (type == boolean.class) {
            return false;
        }
        if (type == int.class) {
            return 0;
        }
        if (type == long.class) {
            return 0L;
        }
        if (type == double.class) {
            return 0.0D;
        }
        return null;
    }

    @Override
    public void close() {
        driverManager.close();
    }
}
