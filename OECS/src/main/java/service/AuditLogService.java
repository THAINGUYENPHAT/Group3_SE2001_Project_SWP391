package service;

import dao.AuditLogDAO;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import java.util.Objects;
import model.Account;
import model.AuditLog;

public class AuditLogService {

    public boolean log(Account actor, String action, String entityType,
            Long entityId, String description, HttpServletRequest request) {

        Integer actorUserId = null;
        String actorIdentifier = null;

        if (actor != null) {
            actorUserId = actor.getAccountId();

            if (actor.getEmail() != null && !actor.getEmail().isBlank()) {
                actorIdentifier = actor.getEmail();
            } else {
                actorIdentifier = actor.getUsername();
            }
        }

        String ipAddress = request == null ? null : request.getRemoteAddr();
        AuditLog auditLog = new AuditLog(actorUserId, actorIdentifier,
                action, entityType, entityId, description, ipAddress);

        return new AuditLogDAO().insert(auditLog);
    }

    public boolean log(String actorIdentifier, String action, String entityType,
            Long entityId, String description, HttpServletRequest request) {

        String ipAddress = request == null ? null : request.getRemoteAddr();
        AuditLog auditLog = new AuditLog(null, actorIdentifier,
                action, entityType, entityId, description, ipAddress);

        return new AuditLogDAO().insert(auditLog);
    }

    public Map<String, Object> getAuditLogPage(String keyword, String action, String entityType, String pageValue) {
        keyword = Objects.toString(keyword, "").trim();
        action = Objects.toString(action, "").trim();
        entityType = Objects.toString(entityType, "").trim();

        if (keyword.length() > 150) {
            keyword = keyword.substring(0, 150);
        }

        int page;

        try {
            page = Math.max(1, Integer.parseInt(pageValue));
        } catch (NumberFormatException ex) {
            page = 1;
        }

        Map<String, Object> result = new AuditLogDAO().searchPage(keyword, action, entityType, page);
        result.put("keyword", keyword);
        result.put("selectedAction", action);
        result.put("selectedEntityType", entityType);

        return result;
    }
}
