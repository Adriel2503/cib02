package com.soundboxd.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.soundboxd.dao.ResenaDAO;
import com.soundboxd.model.EstadoResena;
import com.soundboxd.model.Resena;
import com.soundboxd.model.Rol;
import com.soundboxd.model.Usuario;
import com.soundboxd.util.ReglaNegocioException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** M6 (RF-20 a RF-22) con un DAO en memoria: corre sin SQL Server. */
class ModeracionServiceTest {

    private static final String SIN_PERMISO = "No tienes permiso para esta acción.";

    private final Map<Integer, Resena> filas = new LinkedHashMap<>();
    private ModeracionService moderacion;
    private ResenaServiceImpl resenasService;

    private final Usuario autor = persona(1, Rol.USUARIO);
    private final Usuario otro = persona(2, Rol.USUARIO);
    private final Usuario moderador = persona(3, Rol.MODERADOR);

    private static Usuario persona(int id, Rol rol) {
        Usuario u = new Usuario();
        u.setIdUsuario(id);
        u.setRol(rol);
        u.setActivo(true);
        return u;
    }

    /** DAO de reseñas en memoria. Solo implementa lo que usan los servicios bajo prueba. */
    private ResenaDAO daoEnMemoria() {
        return (ResenaDAO) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[]{ResenaDAO.class},
                (proxy, metodo, args) -> switch (metodo.getName()) {
                    case "buscarPorId" -> Optional.ofNullable(filas.get((Integer) args[0]));
                    case "cambiarEstado" -> {
                        Resena r = filas.get((Integer) args[0]);
                        if (r == null) {
                            throw new ReglaNegocioException("La reseña no existe.");
                        }
                        r.setEstado((EstadoResena) args[1]);
                        yield null;
                    }
                    case "listarPorEstado" -> {
                        List<Resena> lista = new ArrayList<>();
                        for (Resena r : filas.values()) {
                            if (r.getEstado() == args[0]) {
                                lista.add(r);
                            }
                        }
                        yield lista;
                    }
                    case "actualizarContenido" -> {
                        Resena r = filas.get((Integer) args[0]);
                        r.setCalificacion((Integer) args[1]);
                        r.setTexto((String) args[2]);
                        yield null;
                    }
                    case "eliminar" -> {
                        filas.remove((Integer) args[0]);
                        yield null;
                    }
                    default -> throw new UnsupportedOperationException(metodo.getName());
                });
    }

    private Resena resena(int id, int idAutor, EstadoResena estado) {
        Resena r = new Resena();
        r.setIdResena(id);
        r.setIdUsuario(idAutor);
        r.setIdAlbum(10);
        r.setCalificacion(4);
        r.setTexto("texto " + id);
        r.setEstado(estado);
        filas.put(id, r);
        return r;
    }

    private EstadoResena estado(int id) {
        return filas.get(id).getEstado();
    }

    @BeforeEach
    void preparar() {
        ResenaDAO dao = daoEnMemoria();
        moderacion = new ModeracionService(dao);
        resenasService = new ResenaServiceImpl(dao, null);
    }

    // ---------------- Reportar (RF-20) ----------------

    @Test
    void unUsuarioConSesionReportaUnaResenaPublicada() {
        resena(1, 1, EstadoResena.PUBLICADA);
        moderacion.reportar(otro, 1);
        assertEquals(EstadoResena.REPORTADA, estado(1));
    }

    @Test
    void elModeradorTambienPuedeReportar() {
        resena(1, 1, EstadoResena.PUBLICADA);
        moderacion.reportar(moderador, 1);
        assertEquals(EstadoResena.REPORTADA, estado(1));
    }

    @Test
    void unVisitanteNoPuedeReportar() {
        resena(1, 1, EstadoResena.PUBLICADA);
        ReglaNegocioException e = assertThrows(ReglaNegocioException.class, () -> moderacion.reportar(null, 1));
        assertEquals(SIN_PERMISO, e.getMessage());
        assertEquals(EstadoResena.PUBLICADA, estado(1));
    }

    @Test
    void soloSePuedeReportarUnaResenaPublicada() {
        resena(1, 1, EstadoResena.BORRADOR);
        resena(2, 1, EstadoResena.OCULTA);
        resena(3, 1, EstadoResena.REPORTADA);
        for (int id = 1; id <= 3; id++) {
            int idResena = id;
            ReglaNegocioException e = assertThrows(ReglaNegocioException.class,
                    () -> moderacion.reportar(otro, idResena));
            assertEquals("Solo se pueden reportar reseñas publicadas.", e.getMessage());
        }
    }

    @Test
    void reportarUnaResenaQueNoExisteDaUnMensajeClaro() {
        ReglaNegocioException e = assertThrows(ReglaNegocioException.class, () -> moderacion.reportar(otro, 99));
        assertEquals("La reseña no existe.", e.getMessage());
    }

    // ---------------- Listar reportadas (RF-21) ----------------

    @Test
    void elModeradorVeSoloLasResenasReportadas() {
        resena(1, 1, EstadoResena.PUBLICADA);
        resena(2, 1, EstadoResena.REPORTADA);
        resena(3, 1, EstadoResena.OCULTA);
        resena(4, 1, EstadoResena.REPORTADA);
        List<Resena> reportadas = moderacion.listarReportadas(moderador);
        assertEquals(2, reportadas.size());
        assertTrue(reportadas.stream().allMatch(r -> r.getEstado() == EstadoResena.REPORTADA));
    }

    @Test
    void unUsuarioNormalOUnVisitanteNoVenLasReportadas() {
        resena(1, 1, EstadoResena.REPORTADA);
        assertThrows(ReglaNegocioException.class, () -> moderacion.listarReportadas(otro));
        assertThrows(ReglaNegocioException.class, () -> moderacion.listarReportadas(null));
    }

    @Test
    void laRevisionIncluyeReportadasYOcultasPeroNoLasPublicadas() {
        resena(1, 1, EstadoResena.PUBLICADA);
        resena(2, 1, EstadoResena.REPORTADA);
        resena(3, 1, EstadoResena.OCULTA);
        List<Resena> lista = moderacion.listarParaRevision(moderador);
        assertEquals(2, lista.size());
        assertEquals(EstadoResena.REPORTADA, lista.get(0).getEstado());
        assertEquals(EstadoResena.OCULTA, lista.get(1).getEstado());
    }

    @Test
    void unaResenaOcultadaSigueEnRevisionYSePuedeRestituir() {
        resena(1, 1, EstadoResena.REPORTADA);
        moderacion.ocultar(moderador, 1);
        assertEquals(1, moderacion.listarParaRevision(moderador).size());
        moderacion.restituir(moderador, 1);
        assertTrue(moderacion.listarParaRevision(moderador).isEmpty());
    }

    @Test
    void unUsuarioNormalNoVeLaRevision() {
        assertThrows(ReglaNegocioException.class, () -> moderacion.listarParaRevision(otro));
        assertThrows(ReglaNegocioException.class, () -> moderacion.listarParaRevision(null));
    }

    // ---------------- Ocultar (RF-22) ----------------

    @Test
    void unUsuarioNormalNoPuedeOcultar() {
        resena(1, 1, EstadoResena.REPORTADA);
        ReglaNegocioException e = assertThrows(ReglaNegocioException.class, () -> moderacion.ocultar(otro, 1));
        assertEquals(SIN_PERMISO, e.getMessage());
        assertEquals(EstadoResena.REPORTADA, estado(1));
    }

    @Test
    void elAutorTampocoPuedeOcultarSuPropiaResena() {
        resena(1, 1, EstadoResena.PUBLICADA);
        assertThrows(ReglaNegocioException.class, () -> moderacion.ocultar(autor, 1));
        assertEquals(EstadoResena.PUBLICADA, estado(1));
    }

    @Test
    void elModeradorOcultaUnaResenaReportadaOPublicada() {
        resena(1, 1, EstadoResena.REPORTADA);
        resena(2, 1, EstadoResena.PUBLICADA);
        moderacion.ocultar(moderador, 1);
        moderacion.ocultar(moderador, 2);
        assertEquals(EstadoResena.OCULTA, estado(1));
        assertEquals(EstadoResena.OCULTA, estado(2));
    }

    @Test
    void unBorradorNoSeOcultaNiUnaOcultaSeVuelveAOcultar() {
        resena(1, 1, EstadoResena.BORRADOR);
        resena(2, 1, EstadoResena.OCULTA);
        assertThrows(ReglaNegocioException.class, () -> moderacion.ocultar(moderador, 1));
        assertThrows(ReglaNegocioException.class, () -> moderacion.ocultar(moderador, 2));
        assertEquals(EstadoResena.BORRADOR, estado(1));
    }

    // ---------------- Restituir (RF-22) ----------------

    @Test
    void unUsuarioNormalNoPuedeRestituir() {
        resena(1, 1, EstadoResena.OCULTA);
        assertThrows(ReglaNegocioException.class, () -> moderacion.restituir(otro, 1));
        assertThrows(ReglaNegocioException.class, () -> moderacion.restituir(null, 1));
        assertEquals(EstadoResena.OCULTA, estado(1));
    }

    @Test
    void elModeradorRestituyeUnaResenaOcultaOReportada() {
        resena(1, 1, EstadoResena.OCULTA);
        resena(2, 1, EstadoResena.REPORTADA);
        moderacion.restituir(moderador, 1);
        moderacion.restituir(moderador, 2);
        assertEquals(EstadoResena.PUBLICADA, estado(1));
        assertEquals(EstadoResena.PUBLICADA, estado(2));
    }

    @Test
    void noSeRestituyeUnaResenaQueYaEstaPublicada() {
        resena(1, 1, EstadoResena.PUBLICADA);
        ReglaNegocioException e = assertThrows(ReglaNegocioException.class, () -> moderacion.restituir(moderador, 1));
        assertEquals("Solo se pueden restituir reseñas ocultas o reportadas.", e.getMessage());
    }

    // ---------------- Reseñas en moderación quedan congeladas ----------------

    @Test
    void unaResenaReportadaNoSeEditaNiSeElimina() {
        resena(1, 1, EstadoResena.PUBLICADA);
        moderacion.reportar(otro, 1);

        ReglaNegocioException editar = assertThrows(ReglaNegocioException.class,
                () -> resenasService.editar(autor, 1, 5, "cambio"));
        ReglaNegocioException eliminar = assertThrows(ReglaNegocioException.class,
                () -> resenasService.eliminar(autor, 1));

        assertEquals("No puedes editar ni eliminar una reseña en moderación.", editar.getMessage());
        assertEquals("No puedes editar ni eliminar una reseña en moderación.", eliminar.getMessage());
        assertEquals("texto 1", filas.get(1).getTexto());
        assertTrue(filas.containsKey(1));
    }

    @Test
    void unaResenaOcultaTampocoSeEditaYAlRestituirseVuelveAPoderEditarse() {
        resena(1, 1, EstadoResena.PUBLICADA);
        moderacion.reportar(otro, 1);
        moderacion.ocultar(moderador, 1);
        assertThrows(ReglaNegocioException.class, () -> resenasService.editar(autor, 1, 5, "cambio"));

        moderacion.restituir(moderador, 1);
        resenasService.editar(autor, 1, 5, "cambio");

        assertEquals("cambio", filas.get(1).getTexto());
        assertEquals(EstadoResena.PUBLICADA, estado(1));
    }

    @Test
    void cicloCompletoReportarOcultarYRestituir() {
        resena(1, 1, EstadoResena.PUBLICADA);
        moderacion.reportar(otro, 1);
        assertEquals(EstadoResena.REPORTADA, estado(1));
        moderacion.ocultar(moderador, 1);
        assertEquals(EstadoResena.OCULTA, estado(1));
        moderacion.restituir(moderador, 1);
        assertEquals(EstadoResena.PUBLICADA, estado(1));
    }
}
