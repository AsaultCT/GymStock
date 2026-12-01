package co.gymstock;

import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
class AdminRepository {

    private final JdbcTemplate db;

    AdminRepository(JdbcTemplate db) {
        this.db = db;
    }

    String clave(String usuario) {
        List<String> filas = db.queryForList(
            "SELECT password_hash FROM administrador WHERE usuario = ?",
            String.class,
            usuario
        );
        return filas.isEmpty() ? null : filas.getFirst();
    }

    List<String> claves() {
        return db.queryForList("SELECT password_hash FROM administrador", String.class);
    }

    void crear(String usuario, String hash) {
        db.update("INSERT INTO administrador (usuario, password_hash) VALUES (?, ?)", usuario, hash);
    }

    void actualizar(String usuario, String hash) {
        db.update("UPDATE administrador SET password_hash = ? WHERE usuario = ?", hash, usuario);
    }
}
