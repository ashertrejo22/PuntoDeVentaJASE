package org.uacm.puntodeventa;

import java.net.URL;
import java.util.ResourceBundle;
import java.time.LocalDate;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.fxml.Initializable;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.TextField;
import javafx.stage.Stage;
import javafx.stage.FileChooser;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import java.io.File;
import javafx.collections.ObservableList;
import javafx.scene.text.Text;
import org.uacm.puntodeventa.Clases.InformacionProductos;
import org.uacm.puntodeventa.Clases.Producto;
import org.uacm.puntodeventa.Clases.ProductoGranel;
import org.uacm.puntodeventa.Clases.ProductoPerecedero;
import org.uacm.puntodeventa.Clases.ProductoPanaderia;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;

public class ProductoNuevoController implements Initializable {

    @FXML
    private TextField txtFieldNomProducto;
    @FXML
    private TextField txtFielPrecioProv;
    @FXML
    private ComboBox<String> comboBoxTipPro;
    @FXML
    private DatePicker datePickCaducidad;
    @FXML
    private TextField txtFieldCantidad;
    @FXML
    private Button btnSeleccionarImagen;
    @FXML
    private ImageView previewImagen;
    @FXML
    private Text txtCantidad;

    private ObservableList<Producto> productoList;
    private String rutaImagenSeleccionada = null;

    public void setProductoList(ObservableList<Producto> lista) {
        this.productoList = lista;
    }

    @Override
    public void initialize(URL url, ResourceBundle rb) {
        comboBoxTipPro.getItems().addAll("Normal", "Perecedero", "Granel", "Panaderia");
        datePickCaducidad.setDisable(true);

        comboBoxTipPro.setOnAction(e -> {
            if ("Perecedero".equals(comboBoxTipPro.getValue())) {
                datePickCaducidad.setDisable(false);
            } else {
                datePickCaducidad.setDisable(true);
                datePickCaducidad.setValue(null);
            }
        });
    }

    @FXML
    private void seleccionarImagen(ActionEvent event) {
        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("Seleccionar imagen");
        fileChooser.getExtensionFilters().add(
                new FileChooser.ExtensionFilter("Imágenes", "*.png", "*.jpg", "*.jpeg")
        );

        Stage stage = (Stage) btnSeleccionarImagen.getScene().getWindow();
        File file = fileChooser.showOpenDialog(stage);

        if (file != null) {
            try {
                
                Path carpetaDestino = Paths.get("imagenes");
                Files.createDirectories(carpetaDestino);

                // Limpia espacios del nombre y evita sobrescribir archivos iguales
                String nombreLimpio = System.currentTimeMillis() + "_" + file.getName().replaceAll("\\s+", "_");
                Path destino = carpetaDestino.resolve(nombreLimpio);

                Files.copy(file.toPath(), destino, StandardCopyOption.REPLACE_EXISTING);

                // Guardas SOLO el nombre (o "imagenes/" + nombreLimpio) en la BD
                rutaImagenSeleccionada = nombreLimpio;
                previewImagen.setImage(new Image(destino.toUri().toString(), 200, 200, true, true));
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
    }

    @FXML
    private void clickAceptar(ActionEvent event) {
        try {
            if (txtFieldNomProducto.getText().trim().isEmpty()) {
                mostrarMensaje("/pantallas/Nombre.fxml");
                return;
            }

            String precioText = txtFielPrecioProv.getText().trim();
            String cantidadText = txtFieldCantidad.getText().trim();

            if (precioText.isEmpty() || cantidadText.isEmpty()) {
                mostrarMensaje("/pantallas/NumerosValidos.fxml");
                return;
            }

            double precio;
            double cantidad;

            try {
                precio = Double.parseDouble(precioText);
                cantidad = Double.parseDouble(cantidadText);
            } catch (NumberFormatException e) {
                mostrarMensaje("/pantallas/NumerosValidos.fxml");
                return;
            }

            if (precio < 0 || cantidad < 0) {
                mostrarMensaje("/pantallas/NumerosValidos.fxml");
                return;
            }

            if (comboBoxTipPro.getValue() == null) {
                mostrarMensaje("/pantallas/OpcionValida.fxml");
                return;
            }

            String nombre = txtFieldNomProducto.getText().trim();
            String tipo = comboBoxTipPro.getValue();
            LocalDate fecha = null;

            if ("Perecedero".equals(tipo)) {
                fecha = datePickCaducidad.getValue();
                if (fecha == null || !fecha.isAfter(LocalDate.now())) {
                    mostrarMensaje("/pantallas/FechaValida.fxml");
                    return;
                }
            }
            int idTemporal = 0;

            Producto nuevoProducto;

            switch (tipo) {
                case "Perecedero":
                    nuevoProducto = new ProductoPerecedero(idTemporal, nombre, tipo, cantidad, precio, fecha, "Lote-001", rutaImagenSeleccionada, "Perecedero");
                    break;
                case "Granel":
                    nuevoProducto = new ProductoGranel(idTemporal, nombre, tipo, cantidad, precio, rutaImagenSeleccionada, "Kg/Lts", "Granel");
                    break;
                case "Panaderia":
                    nuevoProducto = new ProductoPanaderia(idTemporal, nombre, tipo, cantidad, precio, rutaImagenSeleccionada);
                    break;
                default:
                    nuevoProducto = new Producto(idTemporal, nombre, tipo, cantidad, precio, rutaImagenSeleccionada, "General");
                    break;
            }
            InformacionProductos.getInstance().agregarProducto(nuevoProducto);
            try {
                FXMLLoader loader = new FXMLLoader(getClass().getResource("/pantallas/RegistroExitoso.fxml"));
                Parent root = loader.load();
                RegistroExitosoController controller = loader.getController();
                controller.setDatos(nuevoProducto);
                Stage stageExito = new Stage();
                stageExito.setScene(new Scene(root));
                stageExito.setTitle("Registro Exitoso");
                stageExito.setResizable(false);
                stageExito.show();

                Stage currentStage = (Stage) txtFieldNomProducto.getScene().getWindow();
                currentStage.close();

            } catch (Exception e) {
                e.printStackTrace();
            }

        } catch (Exception e) {
            e.printStackTrace();
            mostrarMensaje("/pantallas/ErrorGeneral.fxml");
        }
    }

    private void mostrarMensaje(String ruta) {
        try {
            Parent root = FXMLLoader.load(ProductoNuevoController.class.getResource(ruta));
            Stage stage = new Stage();
            stage.setScene(new Scene(root));
            stage.initModality(javafx.stage.Modality.APPLICATION_MODAL);
            stage.showAndWait();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    @FXML
    private void clickCancelar(ActionEvent event) {
        Stage stage = (Stage) txtFieldNomProducto.getScene().getWindow();
        stage.close();
    }
}
