package com.soundboxd.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.soundboxd.dao.ResenaDAO;
import com.soundboxd.dao.ResenaDAOImpl;
import com.soundboxd.dao.UsuarioDAOImpl;
import com.soundboxd.model.Album;
import com.soundboxd.model.EstadoResena;
import com.soundboxd.model.Lista;
import com.soundboxd.model.Resena;
import com.soundboxd.model.Rol;
import com.soundboxd.model.Usuario;
import com.soundboxd.pruebas.PruebaConBase;
import com.soundboxd.util.ReglaNegocioException;
import org.junit.jupiter.api.Test;

import java.sql.SQLException;
import java.util.Arrays;
import java.util.List;

/** Reglas que la guía pide comprobar, contra la base real. */
class ReglasDeNegocioTest extends PruebaConBase {

    private final ResenaService resenas = new ResenaServiceImpl();
    private final ListaService listas = new ListaServiceImpl();
    private final SocialService social = new SocialServiceImpl();

    @Test
    void rechazaCalificacionFueraDeRango() {
        Usuario u = crearUsuario(Rol.USUARIO);
        Album a = crearAlbum();
        ReglaNegocioException e = assertThrows(ReglaNegocioException.class,
                () -> resenas.guardarBorrador(u, a.getIdAlbum(), 6, "texto"));
        assertEquals("La calificación debe estar entre 1 y 5.", e.getMessage());
    }

    @Test
    void rechazaUnaSegundaResenaConMensajeClaro() {
        Usuario u = crearUsuario(Rol.USUARIO);
        Album a = crearAlbum();
        Resena borrador = resenas.guardarBorrador(u, a.getIdAlbum(), 4, "texto");
        assertEquals(a.getTitulo(), borrador.getTituloAlbum());
        resenas.publicar(u, borrador.getIdResena());

        ReglaNegocioException e = assertThrows(ReglaNegocioException.class,
                () -> resenas.guardarBorrador(u, a.getIdAlbum(), 5, "otra"));
        assertEquals("Ya escribiste una reseña de este álbum.", e.getMessage());
    }

    @Test
    void unaResenaReportadaUOcultaNoSeEditaNiSeEliminaHastaRestituirla() {
        Usuario u = crearUsuario(Rol.USUARIO);
        Album a = crearAlbum();
        int id = resenas.guardarBorrador(u, a.getIdAlbum(), 4, "texto").getIdResena();
        resenas.publicar(u, id);
        ResenaDAO dao = new ResenaDAOImpl();

        for (EstadoResena estado : List.of(EstadoResena.REPORTADA, EstadoResena.OCULTA)) {
            dao.cambiarEstado(id, estado);
            ReglaNegocioException alEditar = assertThrows(ReglaNegocioException.class,
                    () -> resenas.editar(u, id, 1, "cambiado"));
            ReglaNegocioException alEliminar = assertThrows(ReglaNegocioException.class,
                    () -> resenas.eliminar(u, id));
            assertEquals("No puedes editar ni eliminar una reseña en moderación.", alEditar.getMessage());
            assertEquals(alEditar.getMessage(), alEliminar.getMessage());
        }

        // Restituida: vuelve a poder hacerse.
        dao.cambiarEstado(id, EstadoResena.PUBLICADA);
        resenas.editar(u, id, 5, "corregido");
        assertEquals(5, dao.buscarPorId(id).orElseThrow().getCalificacion());
        resenas.eliminar(u, id);
        assertTrue(dao.buscarPorId(id).isEmpty());
    }

    @Test
    void unAlbumInexistenteNoDejaDatosParciales() throws SQLException {
        Usuario u = crearUsuario(Rol.USUARIO);
        Album a = crearAlbum();

        assertThrows(ReglaNegocioException.class, () -> listas.crearListaConAlbumes(
                u, "Parcial", null, false, List.of(a.getIdAlbum(), Integer.MAX_VALUE)));

        assertEquals(0, contar("SELECT COUNT(*) FROM LISTA WHERE id_usuario = ?", u.getIdUsuario()));
        assertEquals(0, contar("SELECT COUNT(*) FROM LISTA_ALBUM WHERE id_album = ?", a.getIdAlbum()));
    }

    @Test
    void unIdDeAlbumNuloDaUnMensajeClaro() {
        Usuario u = crearUsuario(Rol.USUARIO);

        ReglaNegocioException e = assertThrows(ReglaNegocioException.class, () -> listas.crearListaConAlbumes(
                u, "Con nulo", null, false, Arrays.asList(1, null)));

        assertEquals("La lista contiene un álbum no válido.", e.getMessage());
    }

    @Test
    void unaListaPrivadaSoloLaVeSuDueno() {
        Usuario dueno = crearUsuario(Rol.USUARIO);
        Usuario otro = crearUsuario(Rol.USUARIO);
        Album a = crearAlbum();
        Lista privada = listas.crearListaConAlbumes(dueno, "Privada", null, false, List.of(a.getIdAlbum()));

        assertEquals(1, listas.listarAlbumes(dueno, privada.getIdLista()).size());
        assertThrows(ReglaNegocioException.class, () -> listas.listarAlbumes(otro, privada.getIdLista()));
    }

    @Test
    void sinUsuarioSoloSeObtienenListasPublicas() {
        Usuario dueno = crearUsuario(Rol.USUARIO);
        Album a = crearAlbum();
        int publica = listas.crearListaConAlbumes(dueno, "Pública", null, true, List.of(a.getIdAlbum())).getIdLista();
        int privada = listas.crearListaConAlbumes(dueno, "Privada", null, false, List.of(a.getIdAlbum())).getIdLista();

        assertEquals("Pública", listas.obtenerLista(publica).getNombre());
        ReglaNegocioException e = assertThrows(ReglaNegocioException.class, () -> listas.obtenerLista(privada));
        assertEquals("La lista no existe.", e.getMessage());

        // El dueño la sigue viendo y puede modificarla.
        assertEquals("Privada", listas.obtenerLista(dueno, privada).getNombre());
        listas.quitarAlbum(dueno, privada, a.getIdAlbum());
        assertTrue(listas.listarAlbumes(dueno, privada).isEmpty());
    }

    @Test
    void noSePuedeSeguirUnaCuentaDesactivada() throws SQLException {
        Usuario yo = crearUsuario(Rol.USUARIO);
        Usuario baja = crearUsuario(Rol.USUARIO);
        new UsuarioDAOImpl().desactivar(baja.getIdUsuario());

        ReglaNegocioException e = assertThrows(ReglaNegocioException.class,
                () -> social.seguir(yo, baja.getIdUsuario()));

        assertEquals("El usuario no existe.", e.getMessage());
        assertEquals(0, contar("SELECT COUNT(*) FROM SEGUIMIENTO WHERE id_seguidor = ?", yo.getIdUsuario()));
    }

    @Test
    void unaCuentaDesactivadaSaleDeSeguidosYFeedPeroSusResenasSiguen() throws SQLException {
        Usuario yo = crearUsuario(Rol.USUARIO);
        Usuario autor = crearUsuario(Rol.USUARIO);
        Album a = crearAlbum();
        social.seguir(yo, autor.getIdUsuario());
        Resena borrador = resenas.guardarBorrador(autor, a.getIdAlbum(), 4, "texto");
        resenas.publicar(autor, borrador.getIdResena());
        assertEquals(1, social.actividadReciente(yo, 10).size());

        new UsuarioDAOImpl().desactivar(autor.getIdUsuario());

        assertEquals(0, social.listarSeguidos(yo).size());
        assertEquals(0, social.actividadReciente(yo, 10).size());
        assertEquals(1, resenas.listarPorAlbum(a.getIdAlbum()).size());
        assertEquals(4.0, new CatalogoServiceImpl().promedioAlbum(a.getIdAlbum()), 0.001);
        // Eliminación lógica: el seguimiento no se borra.
        assertEquals(1, contar("SELECT COUNT(*) FROM SEGUIMIENTO WHERE id_seguidor = ?", yo.getIdUsuario()));
    }

    @Test
    void nadiePuedeSeguirseASiMismo() {
        Usuario u = crearUsuario(Rol.USUARIO);
        ReglaNegocioException e = assertThrows(ReglaNegocioException.class,
                () -> social.seguir(u, u.getIdUsuario()));
        assertEquals("No puedes seguirte a ti mismo.", e.getMessage());
    }
}
