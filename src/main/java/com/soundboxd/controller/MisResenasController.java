package com.soundboxd.controller;

import com.soundboxd.model.EstadoResena;
import com.soundboxd.model.Resena;
import com.soundboxd.model.Usuario;
import com.soundboxd.view.Navegador;
import com.soundboxd.view.Servicios;
import com.soundboxd.view.Sesion;
import com.soundboxd.view.Tareas;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.TextArea;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Pantalla misresenas.fxml (M3): consultar, editar y eliminar mis reseñas, en cualquier estado. */
public class MisResenasController {

    private static final String EN_MODERACION = "No puedes editar ni eliminar una reseña en moderación.";

    @FXML
    private ListView<String> lstResenas;
    @FXML
    private Label lblEstado;
    @FXML
    private ComboBox<Integer> cmbCalificacion;
    @FXML
    private TextArea txtTexto;
    @FXML
    private Button btnGuardar;
    @FXML
    private Button btnEliminar;
    @FXML
    private Label lblMensaje;

    private List<Resena> resenas = new ArrayList<>();   // misma posición que lstResenas

    @FXML
    private void initialize() {
        cmbCalificacion.getItems().addAll(1, 2, 3, 4, 5);
        mostrarDetalle(-1);
        lstResenas.getSelectionModel().selectedIndexProperty()
                .addListener((obs, antes, ahora) -> mostrarDetalle(ahora.intValue()));
        if (!Sesion.haySesion()) {
            lblMensaje.setText("Debes iniciar sesión para ver tus reseñas.");
            return;
        }
        recargar(-1, null);
    }

    @FXML
    private void onVolver() {
        Navegador.ir("catalogo");
    }

    @FXML
    private void onGuardar() {
        int pos = lstResenas.getSelectionModel().getSelectedIndex();
        if (pos < 0 || pos >= resenas.size()) {
            lblMensaje.setText("Selecciona la reseña que quieres editar.");
            return;
        }
        Usuario actor = Sesion.getUsuario();
        int id = resenas.get(pos).getIdResena();
        Integer valor = cmbCalificacion.getValue();
        int nota = valor == null ? 0 : valor;   // sin selección, el servicio responde con su mensaje de rango
        String texto = txtTexto.getText();
        Tareas.ejecutarAccion(
                () -> Servicios.resenas().editar(actor, id, nota, texto),
                () -> recargar(pos, "Reseña actualizada."),
                lblMensaje::setText);
    }

    @FXML
    private void onEliminar() {
        int pos = lstResenas.getSelectionModel().getSelectedIndex();
        if (pos < 0 || pos >= resenas.size()) {
            lblMensaje.setText("Selecciona la reseña que quieres eliminar.");
            return;
        }
        Resena resena = resenas.get(pos);
        Alert confirmacion = new Alert(Alert.AlertType.CONFIRMATION,
                "¿Eliminar tu reseña de \"" + resena.getTituloAlbum() + "\"? Esta acción no se puede deshacer.",
                ButtonType.OK, ButtonType.CANCEL);
        confirmacion.setHeaderText(null);
        Optional<ButtonType> respuesta = confirmacion.showAndWait();
        if (respuesta.isEmpty() || respuesta.get() != ButtonType.OK) {
            return;
        }
        Usuario actor = Sesion.getUsuario();
        int id = resena.getIdResena();
        Tareas.ejecutarAccion(
                () -> Servicios.resenas().eliminar(actor, id),
                () -> recargar(-1, "Reseña eliminada."),
                lblMensaje::setText);
    }

    /** Vuelve a pedir mis reseñas; después deja seleccionada la fila indicada (-1 = ninguna) y muestra el mensaje. */
    private void recargar(int seleccionar, String mensaje) {
        Usuario actor = Sesion.getUsuario();
        Tareas.ejecutar(
                () -> Servicios.resenas().listarMias(actor),
                lista -> {
                    resenas = new ArrayList<>(lista);
                    List<String> filas = new ArrayList<>();
                    for (Resena r : resenas) {
                        filas.add(r.getTituloAlbum() + " · " + r.getCalificacion() + "/5 · " + nombreEstado(r.getEstado()));
                    }
                    lstResenas.getItems().setAll(filas);
                    if (seleccionar >= 0 && seleccionar < resenas.size()) {
                        lstResenas.getSelectionModel().select(seleccionar);
                    }
                    mostrarDetalle(lstResenas.getSelectionModel().getSelectedIndex());
                    if (mensaje != null) {
                        lblMensaje.setText(mensaje);
                    } else if (resenas.isEmpty()) {
                        lblMensaje.setText("Aún no tienes reseñas.");
                    }
                },
                lblMensaje::setText);
    }

    /** Muestra la reseña de la fila; si está en moderación, solo se puede leer. */
    private void mostrarDetalle(int pos) {
        if (pos < 0 || pos >= resenas.size()) {
            lblEstado.setText("Selecciona una reseña de la lista.");
            cmbCalificacion.setValue(null);
            txtTexto.setText("");
            habilitarEdicion(false);
            return;
        }
        Resena r = resenas.get(pos);
        lblEstado.setText("Estado: " + nombreEstado(r.getEstado()));
        cmbCalificacion.setValue(r.getCalificacion());
        txtTexto.setText(r.getTexto() == null ? "" : r.getTexto());
        boolean enModeracion = r.getEstado() == EstadoResena.REPORTADA || r.getEstado() == EstadoResena.OCULTA;
        habilitarEdicion(!enModeracion);
        lblMensaje.setText(enModeracion ? EN_MODERACION : "");
    }

    private void habilitarEdicion(boolean habilitada) {
        cmbCalificacion.setDisable(!habilitada);
        txtTexto.setEditable(habilitada);
        btnGuardar.setDisable(!habilitada);
        btnEliminar.setDisable(!habilitada);
    }

    private static String nombreEstado(EstadoResena estado) {
        return switch (estado) {
            case BORRADOR -> "Borrador";
            case PUBLICADA -> "Publicada";
            case REPORTADA -> "Reportada (en revisión)";
            case OCULTA -> "Oculta";
        };
    }
}
