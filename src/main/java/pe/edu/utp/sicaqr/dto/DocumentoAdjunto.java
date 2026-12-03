package pe.edu.utp.sicaqr.dto;

/** Archivo de sustento de una justificación, con su tipo para mostrarlo en el navegador. */
public record DocumentoAdjunto(byte[] contenido, String tipo) {
}
