package pe.edu.utp.sicaqr.servicio;

import pe.edu.utp.sicaqr.dto.CorreccionPeticion;
import pe.edu.utp.sicaqr.dto.FilaAsistencia;
import pe.edu.utp.sicaqr.dto.RegistroDniPeticion;
import pe.edu.utp.sicaqr.dto.RegistroQrPeticion;
import pe.edu.utp.sicaqr.dto.ResultadoRegistro;
import pe.edu.utp.sicaqr.dto.VerificacionDniDto;
import pe.edu.utp.sicaqr.dto.ResumenDia;
import pe.edu.utp.sicaqr.dto.SeccionDto;
import pe.edu.utp.sicaqr.dto.UsuarioSesion;

import java.time.LocalDate;
import java.util.List;

/** Registro y consulta de asistencia. */
public interface ServicioAsistencia {

    /** Registra un ingreso a partir del código QR y lo clasifica (RF-01, RF-02). */
    ResultadoRegistro registrarPorQr(RegistroQrPeticion peticion, UsuarioSesion usuario, String ip);

    /** Registra un ingreso manual por DNI (RF-10). */
    ResultadoRegistro registrarPorDni(RegistroDniPeticion peticion, UsuarioSesion usuario, String ip);

    /** Busca al estudiante por DNI para que el auxiliar verifique su foto antes de registrar (RF-10). */
    VerificacionDniDto verificarDni(String dni);

    /**
     * Registros de un rango de fechas, opcionalmente filtrados por sección (RF-04).
     * El docente solo obtiene los registros de las secciones que tiene asignadas.
     */
    List<FilaAsistencia> consultar(Long idSeccion, LocalDate desde, LocalDate hasta, UsuarioSesion usuario);

    /**
     * Historial del año de un estudiante, buscado por su DNI o su código. El docente solo
     * puede consultar a los estudiantes de sus secciones.
     */
    List<FilaAsistencia> historial(String documento, UsuarioSesion usuario);

    /** Corrige el estado de un registro equivocado; queda en la auditoría con el motivo. */
    FilaAsistencia corregir(Long idRegistro, CorreccionPeticion peticion, UsuarioSesion administrador, String ip);

    /** Indicadores de asistencia de una fecha. */
    ResumenDia resumenDelDia(LocalDate fecha);

    /** Secciones activas que el usuario puede consultar. */
    List<SeccionDto> listarSecciones(UsuarioSesion usuario);
}
