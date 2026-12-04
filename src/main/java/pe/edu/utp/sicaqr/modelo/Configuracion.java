package pe.edu.utp.sicaqr.modelo;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * Entidad de la tabla {@code configuracion}.
 * Parámetros de horario del periodo: entrada, tolerancia, corte y umbrales (RF-02).
 */
@Entity
@Table(name = "configuracion")
public class Configuracion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_configuracion")
    private Long idConfiguracion;

    @ManyToOne
    @JoinColumn(name = "id_periodo")
    private PeriodoAcademico periodo;

    @ManyToOne
    @JoinColumn(name = "id_usuario_creador")
    private Usuario usuarioCreador;

    /** Nivel educativo al que se aplica; null = todos los niveles. */
    @Column(name = "nivel_educativo")
    private String nivelEducativo;

    @Column(name = "hora_entrada")
    private LocalTime horaEntrada;

    @Column(name = "tolerancia_minutos")
    private Integer toleranciaMinutos;

    @Column(name = "hora_corte")
    private LocalTime horaCorte;

    @Column(name = "plazo_justificacion_dias")
    private Integer plazoJustificacionDias;

    @Column(name = "umbral_tardanzas")
    private Integer umbralTardanzas;

    @Column(name = "umbral_inasistencias")
    private Integer umbralInasistencias;

    @Column(name = "desfase_reloj_minutos")
    private Integer desfaseRelojMinutos = 10;

    @Column(name = "vigente_desde")
    private LocalDate vigenteDesde;

    @Column(name = "vigente_hasta")
    private LocalDate vigenteHasta;

    @Column(name = "activo")
    private Boolean activo = true;

    @Column(name = "creado_en")
    private LocalDateTime creadoEn = LocalDateTime.now();

    public Long getIdConfiguracion() { return idConfiguracion; }
    public void setIdConfiguracion(Long idConfiguracion) { this.idConfiguracion = idConfiguracion; }

    public PeriodoAcademico getPeriodo() { return periodo; }
    public void setPeriodo(PeriodoAcademico periodo) { this.periodo = periodo; }

    public Usuario getUsuarioCreador() { return usuarioCreador; }
    public void setUsuarioCreador(Usuario usuarioCreador) { this.usuarioCreador = usuarioCreador; }

    public LocalTime getHoraEntrada() { return horaEntrada; }
    public void setHoraEntrada(LocalTime horaEntrada) { this.horaEntrada = horaEntrada; }

    public Integer getToleranciaMinutos() { return toleranciaMinutos; }
    public void setToleranciaMinutos(Integer toleranciaMinutos) { this.toleranciaMinutos = toleranciaMinutos; }

    public LocalTime getHoraCorte() { return horaCorte; }
    public void setHoraCorte(LocalTime horaCorte) { this.horaCorte = horaCorte; }

    public Integer getPlazoJustificacionDias() { return plazoJustificacionDias; }
    public void setPlazoJustificacionDias(Integer plazoJustificacionDias) { this.plazoJustificacionDias = plazoJustificacionDias; }

    public Integer getUmbralTardanzas() { return umbralTardanzas; }
    public void setUmbralTardanzas(Integer umbralTardanzas) { this.umbralTardanzas = umbralTardanzas; }

    public Integer getUmbralInasistencias() { return umbralInasistencias; }
    public void setUmbralInasistencias(Integer umbralInasistencias) { this.umbralInasistencias = umbralInasistencias; }

    public String getNivelEducativo() { return nivelEducativo; }
    public void setNivelEducativo(String nivelEducativo) { this.nivelEducativo = nivelEducativo; }

    public Integer getDesfaseRelojMinutos() { return desfaseRelojMinutos; }
    public void setDesfaseRelojMinutos(Integer desfaseRelojMinutos) { this.desfaseRelojMinutos = desfaseRelojMinutos; }

    public LocalDate getVigenteDesde() { return vigenteDesde; }
    public void setVigenteDesde(LocalDate vigenteDesde) { this.vigenteDesde = vigenteDesde; }

    public LocalDate getVigenteHasta() { return vigenteHasta; }
    public void setVigenteHasta(LocalDate vigenteHasta) { this.vigenteHasta = vigenteHasta; }

    public Boolean getActivo() { return activo; }
    public void setActivo(Boolean activo) { this.activo = activo; }

    public LocalDateTime getCreadoEn() { return creadoEn; }
    public void setCreadoEn(LocalDateTime creadoEn) { this.creadoEn = creadoEn; }
}
