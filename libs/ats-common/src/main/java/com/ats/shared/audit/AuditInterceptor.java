package com.ats.shared.audit;

import com.ats.shared.audit.AuditEntry.Action;
import com.ats.shared.audit.AuditEntry.Change;
import org.apache.ibatis.executor.Executor;
import org.apache.ibatis.mapping.MappedStatement;
import org.apache.ibatis.mapping.SqlCommandType;
import org.apache.ibatis.plugin.Interceptor;
import org.apache.ibatis.plugin.Intercepts;
import org.apache.ibatis.plugin.Invocation;
import org.apache.ibatis.plugin.Signature;
import org.apache.ibatis.reflection.MetaObject;
import org.apache.ibatis.reflection.SystemMetaObject;
import org.springframework.beans.factory.ObjectProvider;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.time.Clock;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Compares the row before and after every INSERT, UPDATE and DELETE of an audited table that names a row by its
 * {@code id}. A table {@code *_changes} already holds old and new values of settings, which are taken over (UC-04.7).
 */
@Intercepts(@Signature(type = Executor.class, method = "update", args = {MappedStatement.class, Object.class}))
public class AuditInterceptor implements Interceptor {

    public static final String HIDDEN = "(hidden)";

    private static final Pattern TARGET = Pattern.compile("^\\s*(?:INSERT\\s+INTO|UPDATE|DELETE\\s+FROM)\\s+(\\w+)",
            Pattern.CASE_INSENSITIVE);
    private static final Set<String> TECHNICAL = Set.of("id", "version", "created_at", "updated_at", "created_by",
            "updated_by", "deleted_at", "changed_at", "changed_by");
    /** Text columns of a table about people that never hold personal data. */
    private static final Pattern OPEN = Pattern.compile(
            "(.*_)?(status|type|source|medium|campaign|currency|role|provider|round|result|level)");
    /** Anything that could help to sign in, whatever the table. */
    private static final Pattern SECRET = Pattern.compile(".*(password|token|secret|hash).*");
    private static final int MAX_LENGTH = 2000;

    private final ObjectProvider<AuditProperties> properties;
    private final ObjectProvider<AuditTrail> trail;
    private final ObjectProvider<Clock> clock;

    AuditInterceptor(ObjectProvider<AuditProperties> properties, ObjectProvider<AuditTrail> trail,
                     ObjectProvider<Clock> clock) {
        this.properties = properties;
        this.trail = trail;
        this.clock = clock;
    }

    @Override
    public Object intercept(Invocation invocation) throws Throwable {
        MappedStatement statement = (MappedStatement) invocation.getArgs()[0];
        Object parameter = invocation.getArgs()[1];
        Matcher target = TARGET.matcher(statement.getBoundSql(parameter).getSql());
        String table = target.find() ? target.group(1).toLowerCase(Locale.ROOT) : "";
        String entity = properties.getObject().entities().get(table);
        if (entity == null) {
            return invocation.proceed();
        }
        Connection connection = ((Executor) invocation.getTarget()).getTransaction().getConnection();
        boolean insert = statement.getSqlCommandType() == SqlCommandType.INSERT;
        Long id = insert ? null : id(parameter);
        Map<String, Object> before = id == null ? Map.of() : row(connection, table, id);
        Object result = invocation.proceed();
        if (table.endsWith("_changes")) {
            MetaObject change = SystemMetaObject.forObject(parameter);
            record(entity, null, Action.UPDATE, List.of(new Change("settings", text(change.getValue("oldValue")),
                    text(change.getValue("newValue")))));
            return result;
        }
        if (insert) {
            id = id(parameter);
        }
        if (id != null) {
            Map<String, Object> after = row(connection, table, id);
            Action action = insert ? Action.CREATE : after.isEmpty() || !deleted(before) && deleted(after)
                    ? Action.DELETE : Action.UPDATE;
            List<Change> changes = changes(table, before, after);
            if (!changes.isEmpty()) {
                record(entity, id, action, changes);
            }
        }
        return result;
    }

    private void record(String entity, Long id, Action action, List<Change> changes) {
        AuditContext context = AuditContext.current();
        trail.getObject().record(new AuditEntry(entity, id, action, changes, context.userId(), context.ipAddress(),
                clock.getObject().instant()));
    }

    /** Null when the statement changes other rows than one named by its id. */
    private static Long id(Object parameter) {
        if (parameter instanceof Long id) {
            return id;
        }
        MetaObject meta = SystemMetaObject.forObject(parameter);
        return meta.hasGetter("id") && meta.getValue("id") instanceof Long id ? id : null;
    }

    /** In the connection of the statement, so it sees the uncommitted row. The table is one of the settings. */
    private static Map<String, Object> row(Connection connection, String table, Long id) throws SQLException {
        try (PreparedStatement select = connection.prepareStatement("SELECT * FROM " + table + " WHERE id = ?")) {
            select.setLong(1, id);
            try (ResultSet rows = select.executeQuery()) {
                Map<String, Object> row = new LinkedHashMap<>();
                if (rows.next()) {
                    ResultSetMetaData columns = rows.getMetaData();
                    for (int i = 1; i <= columns.getColumnCount(); i++) {
                        row.put(columns.getColumnName(i).toLowerCase(Locale.ROOT), rows.getObject(i));
                    }
                }
                return row;
            }
        }
    }

    private static boolean deleted(Map<String, Object> row) {
        return Boolean.TRUE.equals(row.get("is_deleted"));
    }

    private List<Change> changes(String table, Map<String, Object> before, Map<String, Object> after) {
        boolean personal = properties.getObject().personal().contains(table);
        Set<String> columns = new LinkedHashSet<>(before.keySet());
        columns.addAll(after.keySet());
        columns.removeAll(TECHNICAL);
        List<Change> changes = new ArrayList<>();
        for (String column : columns) {
            Object old = before.get(column);
            Object now = after.get(column);
            if (!Objects.equals(text(old), text(now))) {
                changes.add(new Change(column, shown(column, old, personal), shown(column, now, personal)));
            }
        }
        return changes;
    }

    private static String shown(String column, Object value, boolean personal) {
        boolean plain = value instanceof Number || value instanceof Boolean
                || value instanceof java.util.Date || value instanceof java.time.temporal.Temporal;
        boolean open = !SECRET.matcher(column).matches() && (!personal || plain || OPEN.matcher(column).matches());
        return value == null ? null : open ? text(value) : HIDDEN;
    }

    private static String text(Object value) {
        String text = value == null ? null : value instanceof java.sql.Timestamp time ? time.toInstant().toString()
                : value.toString();
        return text == null || text.length() <= MAX_LENGTH ? text : text.substring(0, MAX_LENGTH) + "…";
    }
}
