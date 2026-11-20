package org.uacm.puntodeventa;

import java.io.IOException;
import java.net.URL;
import java.sql.SQLException;
import java.util.Locale;
import java.util.ResourceBundle;

import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.fxml.Initializable;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.stage.Stage;

import org.uacm.puntodeventa.Clases.AlertasInventario;
import org.uacm.puntodeventa.Clases.ConvierteNumeroLetra;
import org.uacm.puntodeventa.Clases.InformacionProductos;
import org.uacm.puntodeventa.Clases.PedidoReabastecimiento;
import org.uacm.puntodeventa.Clases.Producto;
import org.uacm.puntodeventa.DB.ProductosADB;

/**
 * Controlador de alertas y reabastecimiento. Genera el pedido, actualiza el
 * stock y abre el ticket.
 */
public class ProductosNotificacionesController
        implements Initializable {

    @FXML
    private TableView<Producto> tableViewProductos;

    @FXML
    private TableColumn<Producto, Integer> columnaId;

    @FXML
    private TableColumn<Producto, String> columnaNombre;

    @FXML
    private TableColumn<Producto, Double> columnaStock;

    @FXML
    private TableColumn<Producto, Double> columnaMinimo;

    @FXML
    private TableColumn<Producto, String> columnaProveedor;

    @FXML
    private TableColumn<Producto, Double> columnaCantidad;

    @FXML
    private TableColumn<Producto, String> columnaEstado;

    @FXML
    private Button btnActuStock;

    @FXML
    private Button btnGenerarPedido;

    @FXML
    private Label lblInfo;

    private final ObservableList<Producto> productos
            = InformacionProductos.getInstance().getProductos();

    private final ObservableList<PedidoReabastecimiento> pedidosGenerados
            = FXCollections.observableArrayList();

    @Override
    public void initialize(URL url, ResourceBundle rb) {

        columnaId.setCellValueFactory(
                new PropertyValueFactory<>("ID_producto"));

        columnaNombre.setCellValueFactory(
                new PropertyValueFactory<>("nombre"));

        columnaStock.setCellValueFactory(
                new PropertyValueFactory<>("stock"));

        columnaMinimo.setCellValueFactory(
                new PropertyValueFactory<>("stockMinimo"));

        columnaProveedor.setCellValueFactory(
                new PropertyValueFactory<>("proveedor"));

        columnaCantidad.setCellValueFactory(
                new PropertyValueFactory<>("cantidadReabastecimiento"));

        columnaEstado.setCellValueFactory(
                new PropertyValueFactory<>("estadoInventario"));

        // Semáforo visual en la columna Estado
        columnaEstado.setCellFactory(column -> new TableCell<Producto, String>() {
            @Override
            protected void updateItem(String estado, boolean empty) {
                super.updateItem(estado, empty);

                if (empty || estado == null) {
                    setText(null);
                    setStyle("");
                } else {
                    if (estado.equalsIgnoreCase("Sin existencias")) {
                        setText(estado);
                        setStyle("-fx-background-color: #fdecea; -fx-text-fill: #c62828; -fx-font-weight: bold; -fx-alignment: CENTER;");
                    } else if (estado.equalsIgnoreCase("Stock bajo")) {
                        setText(estado);
                        setStyle("-fx-background-color: #fff3e0; -fx-text-fill: #e65100; -fx-font-weight: bold; -fx-alignment: CENTER;");
                    } else {
                        setText(estado);
                        setStyle("-fx-background-color: #e8f5e9; -fx-text-fill: #2e7d32; -fx-font-weight: bold; -fx-alignment: CENTER;");
                    }
                }
            }
        });

        // Evita la barra de scroll horizontal en la tabla
        tableViewProductos.setColumnResizePolicy(
                TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);

        actualizarTabla();
    }

    /**
     * Actualiza la lista de productos con stock bajo.
     */
    private void actualizarTabla() {

        ObservableList<Producto> alertas
                = FXCollections.observableArrayList(
                        AlertasInventario.obtenerProductosConAlerta(
                                productos));

        tableViewProductos.setItems(alertas);
        tableViewProductos.refresh();

        int cantidad = alertas.size();

        if (cantidad == 0) {
            lblInfo.setText(
                    "No hay productos que necesiten reabastecimiento.");
        } else {
            lblInfo.setText(
                    "Hay " + cantidad
                    + " producto(s) que requieren atención.");
        }
    }

    /**
     * Botón para actualizar las alertas.
     */
    @FXML
    private void actualizarStock(ActionEvent event) {
        actualizarTabla();
    }

    /**
     * Genera automáticamente el pedido y actualiza el inventario.
     */
    @FXML
    private void generarPedido(ActionEvent event) {

        Producto seleccionado
                = tableViewProductos.getSelectionModel()
                        .getSelectedItem();

        if (seleccionado == null) {

            mostrarAlerta(
                    Alert.AlertType.WARNING,
                    "Producto no seleccionado",
                    "Selecciona un producto de la tabla."
            );
            return;
        }

        try {
            // Generar el pedido de reabastecimiento.
            PedidoReabastecimiento pedido
                    = AlertasInventario.generarPedido(seleccionado);

            // Registrar el pedido en la sesión.
            pedidosGenerados.add(pedido);

            // Cantidad solicitada al proveedor.
            double cantidad = pedido.getCantidad();

            // 1. Actualiza el stock en memoria
            seleccionado.agregarStock(cantidad);

            // 2. Guarda el nuevo stock en SQLite
            new ProductosADB().actualizarStock(
                    seleccionado.getID_producto(),
                    seleccionado.getStock()
            );

            // Actualizar las alertas del inventario.
            actualizarTabla();

            // Mostrar el ticket del pedido.
            abrirTicketPedido(pedido, seleccionado);

        } catch (IllegalArgumentException ex) {
            mostrarAlerta(
                    Alert.AlertType.WARNING,
                    "No se pudo generar el pedido",
                    ex.getMessage()
            );
        } catch (SQLException ex) {
            ex.printStackTrace();
            mostrarAlerta(
                    Alert.AlertType.ERROR,
                    "Error de Base de Datos",
                    "Se generó el pedido, pero no se pudo guardar el nuevo stock en SQLite."
            );
        }
    }

    /**
     * Abre la ventana del ticket correspondiente a un pedido de
     * reabastecimiento.
     */
    private void abrirTicketPedido(
            PedidoReabastecimiento pedido,
            Producto producto) {

        try {

            FXMLLoader loader = new FXMLLoader(
                    getClass().getResource("/pantallas/ticket.fxml"));

            Parent root = loader.load();

            // Obtener el controlador existente.
            TicketController controller = loader.getController();

            // Colocar la información del pedido.
            controller.setTicketTexto(
                    crearTextoTicket(pedido, producto));

            // Cambiar el encabezado únicamente en esta ventana.
            cambiarEncabezadoTicket(root);

            Stage stage = new Stage();
            stage.setTitle("Ticket");
            stage.setScene(new Scene(root));
            stage.setResizable(false);
            stage.show();

        } catch (IOException ex) {

            ex.printStackTrace();

            mostrarAlerta(
                    Alert.AlertType.ERROR,
                    "Error al abrir el ticket",
                    "No se pudo cargar la ventana del ticket."
            );
        }
    }

    /**
     * Cambia temporalmente el encabezado del ticket de pedido.
     */
    private void cambiarEncabezadoTicket(Parent root) {

        for (javafx.scene.Node nodo : root.lookupAll(".label")) {

            if (nodo instanceof Label) {

                Label etiqueta = (Label) nodo;

                if ("TICKET DE VENTA".equals(
                        etiqueta.getText().trim())) {

                    etiqueta.setText("TICKET");
                    break;
                }
            }
        }
    }

    public void configurarPermisos(int nivel) {
        if (nivel == 2) { // Empleado
            if (btnGenerarPedido != null) {
                btnGenerarPedido.setDisable(true);
            }
        }
    }

    /**
     * Construye el comprobante del pedido con el mismo formato del ticket de
     * ventas (40 chars).
     */
    private String crearTextoTicket(
            PedidoReabastecimiento pedido,
            Producto producto) {

        double cantidad = pedido.getCantidad();
        double precioUnitario = producto.getPrecio_prov();
        double subtotal = cantidad * precioUnitario;
        double ivaEstimado = subtotal * 0.16;
        double totalEstimado = subtotal + ivaEstimado;

        String nombre = pedido.getNombreProducto();
        if (nombre.length() > 18) {
            nombre = nombre.substring(0, 18);
        }

        StringBuilder sb = new StringBuilder();
        sb.append("========================================\n");
        sb.append("        ABARROTES JASE S.A. DE C.V.\n");
        sb.append("             RFC: JASE230038LH0\n");
        sb.append("    Prol. San Isidro 151, San Lorenzo\n");
        sb.append("         Tezonco, Iztapalapa, CDMX\n");
        sb.append("========================================\n");
        sb.append("       PEDIDO DE REABASTECIMIENTO\n");
        sb.append("----------------------------------------\n");
        sb.append("Folio: ").append(pedido.getFolio()).append("\n");
        sb.append("Fecha: ").append(pedido.getFechaFormateada()).append("\n");
        sb.append("Proveedor: ").append(pedido.getProveedor()).append("\n");
        sb.append("----------------------------------------\n");
        sb.append(String.format("%-20s %5s %10s\n", "PRODUCTO", "CANT", "IMPORTE"));
        sb.append("----------------------------------------\n");
        sb.append(String.format(Locale.US, "%-20s %5.1f $%9.2f\n",
                nombre, cantidad, subtotal));
        sb.append(String.format(Locale.US, "  (Cod: %d | P. Unit: $%.2f)\n",
                pedido.getIdProducto(), precioUnitario));
        sb.append("----------------------------------------\n");
        sb.append(String.format(Locale.US, "SUBTOTAL:           $%.2f MXN\n", subtotal));
        sb.append(String.format(Locale.US, "IVA ESTIMADO (16%%): $%.2f MXN\n", ivaEstimado));
        sb.append(String.format(Locale.US, "TOTAL ESTIMADO:     $%.2f MXN\n", totalEstimado));
        sb.append("SON: ").append(ConvierteNumeroLetra.convertir(totalEstimado)).append("\n");
        sb.append("----------------------------------------\n");
        sb.append("ESTADO: ").append(pedido.getEstado()).append("\n");
        sb.append("RECEPCIÓN: STOCK ACTUALIZADO\n");
        sb.append("========================================\n");
        sb.append("     COMPROBANTE DE REABASTECIMIENTO\n");
        sb.append("========================================\n");

        return sb.toString();
    }

    /**
     * Formatea importes monetarios.
     */
    private String moneda(double importe) {

        return String.format(
                Locale.US,
                "$%,.2f",
                importe);
    }

    /**
     * Formatea las cantidades.
     */
    private String formatoCantidad(double cantidad) {

        if (cantidad == Math.rint(cantidad)) {

            return String.format(
                    Locale.US,
                    "%.0f",
                    cantidad);
        }

        return String.format(
                Locale.US,
                "%.2f",
                cantidad);
    }

    /**
     * Muestra mensajes al usuario.
     */
    private void mostrarAlerta(
            Alert.AlertType tipo,
            String titulo,
            String mensaje) {

        Alert alerta = new Alert(tipo);

        alerta.setTitle(titulo);
        alerta.setHeaderText(null);
        alerta.setContentText(mensaje);
        alerta.showAndWait();
    }

    /**
     * Devuelve los pedidos generados en la sesión.
     */
    public ObservableList<PedidoReabastecimiento>
            getPedidosGenerados() {

        return pedidosGenerados;
    }
}
