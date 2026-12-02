package pe.tisolutions.servicio;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.tisolutions.dominio.Rol;
import pe.tisolutions.dominio.Tecnico;
import pe.tisolutions.dominio.Usuario;
import pe.tisolutions.dto.ServicioDtos.TecnicoFila;
import pe.tisolutions.dto.ServicioDtos.TecnicoRequest;
import pe.tisolutions.dto.ServicioDtos.UsuarioTecnicoOpcion;
import pe.tisolutions.excepcion.ErrorCampo;
import pe.tisolutions.excepcion.RecursoNoEncontradoException;
import pe.tisolutions.excepcion.ValidacionException;
import pe.tisolutions.repositorio.TecnicoRepository;
import pe.tisolutions.repositorio.UsuarioRepository;

import java.util.ArrayList;
import java.util.List;

/** Registro de técnicos (especialidad, zona, teléfono) y su enlace con una cuenta de usuario con rol Técnico. */
@Service
public class TecnicoService {

    private final TecnicoRepository tecnicos;
    private final UsuarioRepository usuarios;

    public TecnicoService(TecnicoRepository tecnicos, UsuarioRepository usuarios) {
        this.tecnicos = tecnicos;
        this.usuarios = usuarios;
    }

    @Transactional(readOnly = true)
    public List<TecnicoFila> listar() {
        return tecnicos.listar().stream().map(TecnicoService::fila).toList();
    }

    /** Cuentas con rol Técnico (para enlazarlas). */
    @Transactional(readOnly = true)
    public List<UsuarioTecnicoOpcion> cuentasTecnico() {
        return usuarios.findAllByOrderByNombreAsc().stream()
                .filter(u -> Rol.TECNICO.equals(u.getRol().getNombre()) && !"BAJA".equals(u.getEstado()))
                .map(u -> new UsuarioTecnicoOpcion(u.getId(), u.getNombre(), u.getEmail())).toList();
    }

    @Transactional
    public void crear(TecnicoRequest r) {
        Usuario u = validar(r, 0);
        tecnicos.save(new Tecnico(texto(r.nombre()), nulo(r.especialidad()), nulo(r.zona()), nulo(r.telefono()), u));
    }

    @Transactional
    public void editar(Integer id, TecnicoRequest r) {
        Tecnico t = tecnicos.findById(id).orElseThrow(() -> new RecursoNoEncontradoException("El técnico no existe."));
        Usuario u = validar(r, id);
        t.actualizar(texto(r.nombre()), nulo(r.especialidad()), nulo(r.zona()), nulo(r.telefono()), u);
    }

    @Transactional
    public void cambiarActivo(Integer id, boolean activo) {
        tecnicos.findById(id).orElseThrow(() -> new RecursoNoEncontradoException("El técnico no existe.")).setActivo(activo);
    }

    /** Al crear una cuenta con rol Técnico, se registra también como técnico (si aún no lo está). */
    @Transactional
    public void registrarDesdeCuenta(Usuario u) {
        if (Rol.TECNICO.equals(u.getRol().getNombre()) && tecnicos.findByUsuarioId(u.getId()).isEmpty()) {
            tecnicos.save(new Tecnico(u.getNombre(), null, null, null, u));
        }
    }

    private Usuario validar(TecnicoRequest r, Integer id) {
        List<ErrorCampo> e = new ArrayList<>();
        if (texto(r.nombre()).isEmpty() || texto(r.nombre()).length() > 100) e.add(new ErrorCampo("nombre", "Ingresa el nombre (máximo 100 caracteres)."));
        if (texto(r.especialidad()).length() > 60) e.add(new ErrorCampo("especialidad", "Máximo 60 caracteres."));
        if (texto(r.zona()).length() > 60) e.add(new ErrorCampo("zona", "Máximo 60 caracteres."));
        if (!texto(r.telefono()).isEmpty() && !texto(r.telefono()).matches("[0-9 +]{6,15}")) e.add(new ErrorCampo("telefono", "Ingresa un teléfono válido."));
        Usuario u = null;
        if (r.usuarioId() != null) {
            u = usuarios.findById(r.usuarioId()).orElse(null);
            if (u == null || !Rol.TECNICO.equals(u.getRol().getNombre())) {
                e.add(new ErrorCampo("usuarioId", "La cuenta debe tener el rol Técnico."));
            } else if (tecnicos.existsByUsuarioIdAndIdNot(u.getId(), id)) {
                e.add(new ErrorCampo("usuarioId", "Esa cuenta ya está enlazada a otro técnico."));
            }
        }
        if (!e.isEmpty()) throw new ValidacionException(e);
        return u;
    }

    private static TecnicoFila fila(Tecnico t) {
        Usuario u = t.getUsuario();
        return new TecnicoFila(t.getId(), t.getNombre(), t.getEspecialidad(), t.getZona(), t.getTelefono(), t.isActivo(),
                u == null ? null : u.getId(), u == null ? null : u.getEmail());
    }

    private static String texto(String s) {
        return s == null ? "" : s.trim().replaceAll("\\s+", " ");
    }

    private static String nulo(String s) {
        String t = texto(s);
        return t.isEmpty() ? null : t;
    }
}
