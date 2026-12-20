package com.milsabores.productos.config;

import java.util.HashMap;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.milsabores.productos.model.Categoria;
import com.milsabores.productos.model.Producto;
import com.milsabores.productos.repository.CategoriaRepository;
import com.milsabores.productos.repository.ProductoRepository;

/**
 * Carga el catálogo inicial (mismos datos de src/data/*.ts del front) si la base está vacía.
 * Desactivado por defecto: se activa con productos.cargar-datos-iniciales=true (solo en desarrollo).
 */
@Component
public class DatosIniciales implements CommandLineRunner {

    private static final String IMG = "https://objectstorage.sa-santiago-1.oraclecloud.com/n/ax2isdqimwmu/b/bucket_jorge/o/images%2Fcatalogo%2F";

    private static final int STOCK_NORMAL = 15;
    private static final int STOCK_BAJO = 3;
    private static final int STOCK_CRITICO = 5;

    // {id, nombre, imagen}
    private static final String[][] CATEGORIAS = {
            {"tortas-cuadradas", "Tortas Cuadradas", "torta-cuadrada-chocolate.png"},
            {"tortas-circulares", "Tortas Circulares", "torta-circular-vainilla.jpg"},
            {"postres-individuales", "Postres Individuales", "mousse-chocolate.webp"},
            {"sin-azucar", "Productos Sin Azúcar", "torta-naranja.jpg"},
            {"tradicional", "Pastelería Tradicional", "empanadas-manzana.jpg"},
            {"sin-gluten", "Productos Sin Gluten", "brownie-sin-gluten.jpg"},
            {"veganos", "Productos Veganos", "torta-vegana-chocolate.webp"},
            {"tortas-especiales", "Tortas Especiales", "torta-cumpleanios.jpg"}
    };

    // {id, categoriaId, nombre, precio, precioOferta ("" si no tiene), imagen, descripcion}
    private static final String[][] PRODUCTOS = {
            {"TC001", "tortas-cuadradas", "Torta Cuadrada de Chocolate", "45000", "", "torta-cuadrada-chocolate.png",
             "Deliciosa torta de chocolate con capas de ganache y un toque de avellanas. Personalizable con mensajes especiales."},
            {"TC002", "tortas-cuadradas", "Torta Cuadrada de Frutas", "50000", "45000", "torta-cuadrada-frutas.jpg",
             "Una mezcla de frutas frescas y crema chantilly sobre un suave bizcocho de vainilla, ideal para celebraciones."},
            {"TT001", "tortas-circulares", "Torta Circular de Vainilla", "40000", "", "torta-circular-vainilla.jpg",
             "Bizcocho de vainilla clásico relleno con crema pastelera y cubierto con un glaseado dulce, perfecto para cualquier ocasión."},
            {"TT002", "tortas-circulares", "Torta Circular de Manjar", "42000", "", "torta-circular-manjar.webp",
             "Torta tradicional chilena con manjar y nueces, un deleite para los amantes de los sabores dulces y clásicos."},
            {"PI001", "postres-individuales", "Mousse de Chocolate", "5000", "", "mousse-chocolate.webp",
             "Postre individual cremoso y suave, hecho con chocolate de alta calidad, ideal para los amantes del chocolate."},
            {"PI002", "postres-individuales", "Tiramisú Clásico", "5500", "4500", "tiramisu.jfif",
             "Un postre italiano individual con capas de café, mascarpone y cacao, perfecto para finalizar cualquier comida."},
            {"PSA001", "sin-azucar", "Torta Sin Azúcar de Naranja", "48000", "", "torta-naranja.jpg",
             "Torta ligera y deliciosa, endulzada naturalmente, ideal para quienes buscan opciones más saludables."},
            {"PSA002", "sin-azucar", "Cheesecake Sin Azúcar", "47000", "", "cheescake-sin-azucar.jpg",
             "Suave y cremoso, este cheesecake es una opción perfecta para disfrutar sin culpa."},
            {"PT001", "tradicional", "Empanada de Manzana", "3000", "2500", "empanadas-manzana.jpg",
             "Pastelería tradicional rellena de manzanas especiadas, perfecta para un dulce desayuno o merienda."},
            {"PT002", "tradicional", "Tarta de Santiago", "6000", "", "tarta-de-santiago.jpg",
             "Tradicional tarta española hecha con almendras, azúcar y huevos, una delicia para los amantes de los postres clásicos."},
            {"PG001", "sin-gluten", "Brownie Sin Gluten", "4000", "", "brownie-sin-gluten.jpg",
             "Rico y denso, este brownie es perfecto para quienes necesitan evitar el gluten sin sacrificar el sabor."},
            {"PG002", "sin-gluten", "Pan Sin Gluten", "3500", "", "pan-sin-gluten.jpg",
             "Suave y esponjoso, ideal para sandwiches o para acompañar cualquier comida."},
            {"PV001", "veganos", "Torta Vegana de Chocolate", "50000", "", "torta-vegana-chocolate.webp",
             "Torta de chocolate húmeda y deliciosa, hecha sin productos de origen animal, perfecto para veganos."},
            {"PV002", "veganos", "Galletas Veganas de Avena", "4500", "3900", "galletas-veganas-avena.jpg",
             "Crujientes y sabrosas, estas galletas son una excelente opción para un snack saludable y vegano."},
            {"TE001", "tortas-especiales", "Torta Especial de Cumpleaños", "55000", "49900", "torta-cumpleanios.jpg",
             "Diseñada especialmente para celebraciones, personalizable con decoraciones y mensajes únicos."},
            {"TE002", "tortas-especiales", "Torta Especial de Boda", "60000", "", "torta-boda.jpg",
             "Elegante y deliciosa, esta torta está diseñada para ser el centro de atención en cualquier boda."}
    };

    private final CategoriaRepository categoriaRepository;
    private final ProductoRepository productoRepository;
    private final boolean activo;

    public DatosIniciales(CategoriaRepository categoriaRepository, ProductoRepository productoRepository,
            @Value("${productos.cargar-datos-iniciales:false}") boolean activo) {
        this.categoriaRepository = categoriaRepository;
        this.productoRepository = productoRepository;
        this.activo = activo;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (!activo || categoriaRepository.count() > 0) return;

        Map<String, Categoria> categorias = new HashMap<>();
        for (String[] fila : CATEGORIAS) {
            Categoria categoria = new Categoria();
            categoria.setId(fila[0]);
            categoria.setNombre(fila[1]);
            categoria.setImagen(IMG + fila[2]);
            categorias.put(fila[0], categoriaRepository.save(categoria));
        }

        for (int i = 0; i < PRODUCTOS.length; i++) {
            String[] fila = PRODUCTOS[i];
            Producto producto = new Producto();
            producto.setId(fila[0]);
            producto.setCategoria(categorias.get(fila[1]));
            producto.setNombre(fila[2]);
            producto.setPrecio(Integer.valueOf(fila[3]));
            producto.setPrecioOferta(fila[4].isEmpty() ? null : Integer.valueOf(fila[4]));
            producto.setImagen(IMG + fila[5]);
            producto.setDescripcion(fila[6]);
            producto.setStock(i % 3 == 0 ? STOCK_BAJO : STOCK_NORMAL);
            producto.setStockCritico(STOCK_CRITICO);
            productoRepository.save(producto);
        }
    }
}
