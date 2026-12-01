package co.gymstock;

import java.sql.Statement;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

@Component
class Base {

    final JdbcTemplate db;

    Base(JdbcTemplate db) {
        this.db = db;
    }

    List<Map<String, Object>> rows(String sql, Object... args) {
        return db.queryForList(sql, args);
    }

    Map<String, Object> one(String sql, Object... args) {
        List<Map<String, Object>> rs = rows(sql, args);
        if (rs.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Registro no encontrado");
        }
        return rs.getFirst();
    }

    static ResponseStatusException conflict(String m) {
        return new ResponseStatusException(HttpStatus.CONFLICT, m);
    }

    long insert(String sql, Object... args) {
        GeneratedKeyHolder keys = new GeneratedKeyHolder();
        db.update(con -> {
            java.sql.PreparedStatement st = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
            for (int i = 0; i < args.length; i++) {
                st.setObject(i + 1, args[i]);
            }
            return st;
        }, keys);
        return Objects.requireNonNull(keys.getKey()).longValue();
    }

    long save(String table, String cols, Long id, Object... args) {
        String[] fields = cols.split(",");
        if (id == null) {
            String placeholders = "?";
            for (int i = 1; i < fields.length; i++) {
                placeholders += ",?";
            }
            String sql = "INSERT INTO " + table + " (" + cols + ") VALUES (" + placeholders + ")";
            return insert(sql, args);
        }

        String assignments = fields[0] + "=?";
        for (int i = 1; i < fields.length; i++) {
            assignments += "," + fields[i] + "=?";
        }
        Object[] values = Arrays.copyOf(args, args.length + 1);
        values[args.length] = id;
        one("SELECT id FROM " + table + " WHERE id=? FOR UPDATE", id);
        db.update("UPDATE " + table + " SET " + assignments + " WHERE id=?", values);
        return id;
    }
}
