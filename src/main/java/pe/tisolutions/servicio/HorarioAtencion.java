package pe.tisolutions.servicio;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import pe.tisolutions.excepcion.ErrorCampo;

import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Horario de atención de la empresa (se configura en application.properties, app.horario.*).
 * Ejemplo: lunes a viernes 08:00-18:00, sábado 08:00-13:00 (medio día), domingo cerrado.
 * Las visitas e instalaciones solo se pueden programar dentro de este horario.
 */
@Component
public class HorarioAtencion {

    /** Hora que separa "mañana" de "tarde" en la disponibilidad del cliente. */
    public static final LocalTime MEDIODIA = LocalTime.of(13, 0);

    private static final DateTimeFormatter HH_MM = DateTimeFormatter.ofPattern("HH:mm");
    private static final String[] NOMBRES = {"lunes", "martes", "miércoles", "jueves", "viernes", "sábado", "domingo"};

    public record Franja(LocalTime abre, LocalTime cierra) {
    }

    private final Map<DayOfWeek, Franja> dias = new EnumMap<>(DayOfWeek.class);
    private final int anticipacionMinutos;

    public HorarioAtencion(@Value("${app.horario.lunes-viernes:08:00-18:00}") String lunesViernes,
                           @Value("${app.horario.sabado:08:00-13:00}") String sabado,
                           @Value("${app.horario.domingo:}") String domingo,
                           @Value("${app.horario.anticipacion-minutos:120}") int anticipacionMinutos) {
        Franja lv = leer(lunesViernes);
        for (DayOfWeek d : List.of(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY)) {
            dias.put(d, lv);
        }
        dias.put(DayOfWeek.SATURDAY, leer(sabado));
        dias.put(DayOfWeek.SUNDAY, leer(domingo));
        this.anticipacionMinutos = anticipacionMinutos;
    }

    /** "08:00-13:00" -> franja; vacío -> ese día no se atiende. */
    static Franja leer(String texto) {
        if (texto == null || texto.isBlank()) {
            return null;
        }
        String[] p = texto.trim().split("-");
        Franja f = new Franja(LocalTime.parse(p[0].trim()), LocalTime.parse(p[1].trim()));
        if (!f.cierra().isAfter(f.abre())) {
            throw new IllegalArgumentException("Horario inválido: " + texto);
        }
        return f;
    }

    /** Horario del día, o null si ese día no se atiende. */
    public Franja de(DayOfWeek dia) {
        return dias.get(dia);
    }

    /**
     * Horario por día para la pantalla, con la numeración de JavaScript (0 = domingo ... 6 = sábado).
     * Un día sin atención no aparece.
     */
    public Map<Integer, Map<String, String>> porDiaJs() {
        Map<Integer, Map<String, String>> r = new java.util.TreeMap<>();
        for (DayOfWeek d : DayOfWeek.values()) {
            Franja f = de(d);
            if (f != null) {
                r.put(d.getValue() % 7, Map.of("abre", f.abre().format(HH_MM), "cierra", f.cierra().format(HH_MM)));
            }
        }
        return r;
    }

    public int getAnticipacionMinutos() {
        return anticipacionMinutos;
    }

    /** Ese día se atiende por la tarde (después del mediodía). */
    public boolean atiendeTarde(DayOfWeek dia) {
        Franja f = de(dia);
        return f != null && f.cierra().isAfter(MEDIODIA);
    }

    /** "Lunes a viernes de 08:00 a 18:00 · Sábado de 08:00 a 13:00 · Domingo: no se atiende" */
    public String texto() {
        return "Lunes a viernes " + tramo(de(DayOfWeek.MONDAY)) + " · Sábado " + tramo(de(DayOfWeek.SATURDAY))
                + " · Domingo " + tramo(de(DayOfWeek.SUNDAY));
    }

    private static String tramo(Franja f) {
        return f == null ? "no se atiende" : "de " + f.abre().format(HH_MM) + " a " + f.cierra().format(HH_MM);
    }

    /**
     * Revisa que el servicio caiga dentro del horario de atención y con la anticipación mínima.
     * Devuelve los errores por campo (inicio / fin); lista vacía si está bien.
     */
    public List<ErrorCampo> validar(LocalDateTime inicio, LocalDateTime fin, LocalDateTime ahora) {
        List<ErrorCampo> e = new ArrayList<>();
        if (inicio == null || fin == null) {
            return e;
        }
        Franja fi = de(inicio.getDayOfWeek());
        if (fi == null) {
            e.add(new ErrorCampo("inicio", "El " + nombre(inicio.getDayOfWeek()) + " no se atiende. Horario: " + texto() + "."));
        } else if (inicio.toLocalTime().isBefore(fi.abre()) || !inicio.toLocalTime().isBefore(fi.cierra())) {
            e.add(new ErrorCampo("inicio", "El " + nombre(inicio.getDayOfWeek()) + " se atiende " + tramo(fi) + "."));
        } else if (inicio.isBefore(ahora.plusMinutes(anticipacionMinutos))) {
            e.add(new ErrorCampo("inicio", "Programa con al menos " + anticipacion() + " de anticipación, para que el técnico llegue a tiempo."));
        }

        Franja ff = de(fin.getDayOfWeek());
        if (ff == null) {
            e.add(new ErrorCampo("fin", "El " + nombre(fin.getDayOfWeek()) + " no se atiende; el trabajo debe terminar en un día hábil."));
        } else if (!fin.toLocalTime().isAfter(ff.abre()) || fin.toLocalTime().isAfter(ff.cierra())) {
            e.add(new ErrorCampo("fin", "El " + nombre(fin.getDayOfWeek()) + " se atiende " + tramo(ff)
                    + "; el fin estimado debe estar dentro de ese horario."));
        }
        return e;
    }

    private String anticipacion() {
        return anticipacionMinutos % 60 == 0
                ? (anticipacionMinutos / 60) + (anticipacionMinutos == 60 ? " hora" : " horas")
                : anticipacionMinutos + " minutos";
    }

    public static String nombre(DayOfWeek d) {
        return NOMBRES[d.getValue() - 1];
    }
}
