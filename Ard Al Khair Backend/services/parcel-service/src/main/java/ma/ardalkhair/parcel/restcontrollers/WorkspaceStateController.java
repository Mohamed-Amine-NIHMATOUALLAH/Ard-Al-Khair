package ma.ardalkhair.parcel.restcontrollers;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/parcels/workspace")
public class WorkspaceStateController {
    private final JdbcTemplate jdbc;
    private final ObjectMapper mapper;
    public WorkspaceStateController(JdbcTemplate jdbc, ObjectMapper mapper) {
        this.jdbc = jdbc;
        this.mapper = mapper;
    }

    private String subject(Jwt jwt) {
        if (jwt == null || jwt.getSubject() == null || jwt.getSubject().isBlank())
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentification requise");
        return jwt.getSubject();
    }

    @GetMapping
    public JsonNode get(@AuthenticationPrincipal Jwt jwt) {
        var rows = jdbc.query("SELECT payload::text FROM workspace_state WHERE owner_subject = ?",
                (rs, index) -> rs.getString(1), subject(jwt));
        if (rows.isEmpty()) return mapper.createObjectNode();
        try { return mapper.readTree(rows.get(0)); }
        catch (Exception ex) { throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "État illisible", ex); }
    }

    @PutMapping
    public void put(@AuthenticationPrincipal Jwt jwt, @RequestBody JsonNode payload) {
        if (!payload.isObject() || payload.toString().length() > 1_000_000)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "État invalide");
        jdbc.update("INSERT INTO workspace_state (owner_subject, payload) VALUES (?, ?::jsonb) " +
                "ON CONFLICT (owner_subject) DO UPDATE SET payload = EXCLUDED.payload, updated_at = clock_timestamp()",
                subject(jwt), payload.toString());
    }
}
