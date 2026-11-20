package org.uacm.puntodeventa.Clases;

import java.io.File;
import java.net.URL;
import javafx.scene.image.Image;

public class GestorImagenes {

    private static final String IMAGEN_DEFECTO = "/image/Logo3.png";

    public static Image cargarImagen(String rutaGuardada, double ancho, double alto) {
        if (rutaGuardada != null && !rutaGuardada.trim().isEmpty()) {
            try {
                // 1. Si es una ruta vieja completa (file:/...)
                if (rutaGuardada.startsWith("file:")) {
                    File f = new File(new java.net.URI(rutaGuardada));
                    if (f.exists()) {
                        return new Image(rutaGuardada, ancho, alto, true, true);
                    }
                }

                // 2. Buscar en la carpeta local "imagenes/"
                File archivoLocal = new File("imagenes", new File(rutaGuardada).getName());
                if (archivoLocal.exists()) {
                    return new Image(archivoLocal.toURI().toString(), ancho, alto, true, true);
                }

                // 3. Respaldo: buscar en resources (/ProductosImagenes/)
                String nombreArchivo = new File(rutaGuardada).getName();
                URL recurso = GestorImagenes.class.getResource("/ProductosImagenes/" + nombreArchivo);
                if (recurso != null) {
                    return new Image(recurso.toExternalForm(), ancho, alto, true, true);
                }
            } catch (Exception e) {
                System.err.println("No se pudo cargar imagen: " + rutaGuardada);
            }
        }

        // 4. Si no existe o es null, devuelve el logo por defecto para no romper la vista
        URL defecto = GestorImagenes.class.getResource(IMAGEN_DEFECTO);
        return defecto != null ? new Image(defecto.toExternalForm(), ancho, alto, true, true) : null;
    }
}