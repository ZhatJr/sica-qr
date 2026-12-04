package pe.edu.utp.sicaqr.dto;

import java.time.LocalDateTime;

/** Entrada de la bitácora de auditoría (V13). */
public record AuditoriaDto(Long idAuditoria, LocalDateTime realizadoEn, String usuario, String operacion,
                           String tabla, Long idAfectado, String detalle, String ip) {
}
