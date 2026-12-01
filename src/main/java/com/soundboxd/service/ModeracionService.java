package com.soundboxd.service;

import com.soundboxd.dao.ResenaDAO;
import com.soundboxd.dao.ResenaDAOImpl;
import com.soundboxd.model.EstadoResena;
import com.soundboxd.model.Resena;
import com.soundboxd.model.Usuario;
import com.soundboxd.security.ControlAcceso;
import com.soundboxd.util.ReglaNegocioException;

import java.util.ArrayList;
import java.util.List;

/**
 * M6: moderación de reseñas (RF-20, RF-21, RF-22).
 * <pre>
 *   PUBLICADA --reportar--> REPORTADA --ocultar--> OCULTA
 *        ^                      |                    |
 *        +------ restituir -----+---- restituir -----+
 * </pre>
 * Orden en cada método: permiso, existencia, regla de estado, DAO.
 * Una reseña REPORTADA u OCULTA no se edita ni se elimina (lo aplica ResenaServiceImpl);
 * una OCULTA deja de verse en el álbum y de contar en el promedio (lo aplican los DAO).
 */
public class ModeracionService {

    private final ResenaDAO resenas;

    public ModeracionService() {
        this(new ResenaDAOImpl());
    }

    public ModeracionService(ResenaDAO resenas) {
        this.resenas = resenas;
    }

    /** Cualquier cuenta con sesión reporta una reseña publicada: PUBLICADA -> REPORTADA. */
    public void reportar(Usuario actor, int idResena) {
        ControlAcceso.exigirSesion(actor);
        Resena r = buscar(idResena);
        if (r.getEstado() != EstadoResena.PUBLICADA) {
            throw new ReglaNegocioException("Solo se pueden reportar reseñas publicadas.");
        }
        resenas.cambiarEstado(idResena, EstadoResena.REPORTADA);
    }

    /** Solo moderador: reseñas en estado REPORTADA, las más recientes primero. */
    public List<Resena> listarReportadas(Usuario actor) {
        ControlAcceso.exigirModerador(actor);
        return resenas.listarPorEstado(EstadoResena.REPORTADA);
    }

    /**
     * Solo moderador: reseñas por revisar, es decir REPORTADA primero y luego OCULTA, para poder
     * ocultar las reportadas y restituir las ocultas. Cada grupo va con las más recientes primero.
     */
    public List<Resena> listarParaRevision(Usuario actor) {
        ControlAcceso.exigirModerador(actor);
        List<Resena> lista = new ArrayList<>(resenas.listarPorEstado(EstadoResena.REPORTADA));
        lista.addAll(resenas.listarPorEstado(EstadoResena.OCULTA));
        return lista;
    }

    /** Solo moderador: PUBLICADA o REPORTADA -> OCULTA (sale del álbum y del promedio). */
    public void ocultar(Usuario actor, int idResena) {
        ControlAcceso.exigirModerador(actor);
        Resena r = buscar(idResena);
        if (r.getEstado() != EstadoResena.PUBLICADA && r.getEstado() != EstadoResena.REPORTADA) {
            throw new ReglaNegocioException("Solo se pueden ocultar reseñas publicadas o reportadas.");
        }
        resenas.cambiarEstado(idResena, EstadoResena.OCULTA);
    }

    /** Solo moderador: OCULTA o REPORTADA -> PUBLICADA (vuelve a verse y a contar). */
    public void restituir(Usuario actor, int idResena) {
        ControlAcceso.exigirModerador(actor);
        Resena r = buscar(idResena);
        if (r.getEstado() != EstadoResena.OCULTA && r.getEstado() != EstadoResena.REPORTADA) {
            throw new ReglaNegocioException("Solo se pueden restituir reseñas ocultas o reportadas.");
        }
        resenas.cambiarEstado(idResena, EstadoResena.PUBLICADA);
    }

    private Resena buscar(int idResena) {
        return resenas.buscarPorId(idResena)
                .orElseThrow(() -> new ReglaNegocioException("La reseña no existe."));
    }
}
