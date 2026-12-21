package com.milsabores.productos.service;

import java.text.Normalizer;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.milsabores.productos.dto.request.CategoriaRequestDTO;
import com.milsabores.productos.dto.request.ProductoRequestDTO;
import com.milsabores.productos.dto.response.CategoriaResponseDTO;
import com.milsabores.productos.dto.response.PaginaResponseDTO;
import com.milsabores.productos.dto.response.ProductoResponseDTO;
import com.milsabores.productos.exception.ConflictException;
import com.milsabores.productos.exception.ResourceNotFoundException;
import com.milsabores.productos.exception.SolicitudInvalidaException;
import com.milsabores.productos.model.Categoria;
import com.milsabores.productos.model.Producto;
import com.milsabores.productos.repository.CategoriaRepository;
import com.milsabores.productos.repository.DetalleBoletaRepository;
import com.milsabores.productos.repository.ProductoRepository;

@Service
public class ProductosService {

    private static final Logger log = LoggerFactory.getLogger(ProductosService.class);

    private static final String IMAGEN_POR_DEFECTO =
            "https://objectstorage.sa-santiago-1.oraclecloud.com/n/ax2isdqimwmu/b/bucket_jorge/o/images%2Flogo.jpeg";
    private static final int STOCK_CRITICO_POR_DEFECTO = 5;
    /** Tope de tamaño de página para evitar respuestas gigantes por parámetros abusivos (M2). */
    private static final int MAX_TAMANO_PAGINA = 100;
    private static final String MENSAJE_REVISAR = "Revisa los campos marcados.";

    private final ProductoRepository productoRepository;
    private final CategoriaRepository categoriaRepository;
    private final DetalleBoletaRepository detalleBoletaRepository;

    public ProductosService(ProductoRepository productoRepository, CategoriaRepository categoriaRepository,
            DetalleBoletaRepository detalleBoletaRepository) {
        this.productoRepository = productoRepository;
        this.categoriaRepository = categoriaRepository;
        this.detalleBoletaRepository = detalleBoletaRepository;
    }

    // ═══════════════════════════════════════
    // MAPPERS (internos simples)
    // ═══════════════════════════════════════

    private ProductoResponseDTO toProductoDTO(Producto p) {
        ProductoResponseDTO dto = new ProductoResponseDTO();
        dto.setId(p.getId());
        dto.setNombre(p.getNombre());
        dto.setCategoriaId(p.getCategoria().getId());
        dto.setPrecio(p.getPrecio());
        dto.setPrecioOferta(p.getPrecioOferta());
        dto.setImagen(p.getImagen());
        dto.setDescripcion(p.getDescripcion());
        dto.setStock(p.getStock());
        dto.setStockCritico(p.getStockCritico());
        return dto;
    }

    private CategoriaResponseDTO toCategoriaDTO(Categoria c) {
        CategoriaResponseDTO dto = new CategoriaResponseDTO();
        dto.setId(c.getId());
        dto.setNombre(c.getNombre());
        dto.setImagen(c.getImagen());
        return dto;
    }

    // ═══════════════════════════════════════
    // REGLAS Y UTILIDADES (mismas reglas que utils/carrito.ts del front)
    // ═══════════════════════════════════════

    private static boolean esStockCritico(Producto p) {
        return p.getStock() <= p.getStockCritico();
    }

    /** Minusculas y sin tildes, para buscar igual que normalizarTexto del front. */
    private static String normalizar(String texto) {
        if (texto == null) return "";
        return Normalizer.normalize(texto, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT)
                .trim();
    }

    private static String crearSlug(String texto) {
        return normalizar(texto)
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("^-+|-+$", "");
    }

    private static String normalizarId(String id) {
        return id == null ? "" : id.trim().toUpperCase(Locale.ROOT);
    }

    private static String textoOnull(String texto) {
        return (texto == null || texto.isBlank()) ? null : texto.trim();
    }

    // ═══════════════════════════════════════
    // PRODUCTO
    // ═══════════════════════════════════════

    @Transactional(readOnly = true)
    public PaginaResponseDTO<ProductoResponseDTO> listar(String busqueda, String categoriaId,
            Boolean soloDisponibles, Integer pagina, Integer tamanoPagina) {

        String termino = normalizar(busqueda);
        boolean disponibles = Boolean.TRUE.equals(soloDisponibles);

        List<Producto> filtrados = productoRepository.findAll(Sort.by("nombre")).stream()
                .filter(p -> categoriaId == null || categoriaId.isBlank()
                        || p.getCategoria().getId().equals(categoriaId))
                .filter(p -> !disponibles || p.getStock() >= 1)
                .filter(p -> termino.isEmpty()
                        || normalizar(p.getNombre()).contains(termino)
                        || normalizar(p.getDescripcion()).contains(termino))
                .toList();

        int total = filtrados.size();
        int tamano = (tamanoPagina != null && tamanoPagina > 0)
                ? Math.min(tamanoPagina, MAX_TAMANO_PAGINA)
                : Math.max(total, 1);
        int totalPaginas = Math.max(1, (int) Math.ceil((double) total / tamano));
        int actual = Math.min(Math.max(1, pagina == null ? 1 : pagina), totalPaginas);
        int desde = (int) Math.min((long) (actual - 1) * tamano, total);
        int hasta = (int) Math.min((long) desde + tamano, total);

        List<ProductoResponseDTO> items = filtrados.subList(desde, hasta).stream()
                .map(this::toProductoDTO)
                .toList();

        return new PaginaResponseDTO<>(items, total, actual, tamano);
    }

    @Transactional(readOnly = true)
    public ProductoResponseDTO buscarPorId(String id) {
        log.info("[ProductosService] Buscando producto id={}", id);
        return productoRepository.findById(normalizarId(id))
                .map(this::toProductoDTO)
                .orElseThrow(() -> new ResourceNotFoundException("Producto no encontrado: " + id));
    }

    @Transactional(readOnly = true)
    public List<ProductoResponseDTO> buscarPorIds(List<String> ids) {
        if (ids == null || ids.isEmpty()) return List.of();
        Set<String> normalizados = new HashSet<>();
        ids.forEach(id -> normalizados.add(normalizarId(id)));
        return productoRepository.findAllById(normalizados).stream()
                .map(this::toProductoDTO)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ProductoResponseDTO> listarOfertas() {
        return productoRepository.findAll(Sort.by("nombre")).stream()
                .filter(ReglasDescuento::estaEnOferta)
                .map(this::toProductoDTO)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ProductoResponseDTO> listarCriticos() {
        return productoRepository.findAll(Sort.by("nombre")).stream()
                .filter(ProductosService::esStockCritico)
                .map(this::toProductoDTO)
                .toList();
    }

    @Transactional
    public ProductoResponseDTO crear(ProductoRequestDTO dto) {
        String id = normalizarId(dto.getId());
        if (id.isEmpty()) {
            throw new SolicitudInvalidaException(MENSAJE_REVISAR, Map.of("id", "Ingresa un código de producto."));
        }
        if (productoRepository.existsById(id)) {
            throw new ConflictException("El código de producto ya existe.", Map.of("id", "Ingresa un código único."));
        }

        Producto producto = new Producto();
        producto.setId(id);
        aplicarDatos(producto, dto);

        Producto guardado = productoRepository.save(producto);
        log.info("[ProductosService] Producto creado id={}", guardado.getId());
        return toProductoDTO(guardado);
    }

    @Transactional
    public ProductoResponseDTO actualizar(String id, ProductoRequestDTO dto) {
        Producto producto = productoRepository.findById(normalizarId(id))
                .orElseThrow(() -> new ResourceNotFoundException("Producto no encontrado: " + id));

        aplicarDatos(producto, dto);

        return toProductoDTO(productoRepository.save(producto));
    }

    @Transactional
    public void eliminar(String id) {
        String normalizado = normalizarId(id);
        if (!productoRepository.existsById(normalizado)) {
            throw new ResourceNotFoundException("Producto no encontrado: " + id);
        }
        long ventas = detalleBoletaRepository.countByProducto_Id(normalizado);
        if (ventas > 0) {
            throw new ConflictException("No se puede eliminar: el producto aparece en " + ventas
                    + " boleta(s). Deja su stock en 0 para retirarlo del catálogo.");
        }
        productoRepository.deleteById(normalizado);
        log.info("[ProductosService] Producto eliminado id={}", normalizado);
    }

    /** Valida las reglas de negocio y copia los datos del DTO a la entidad. */
    private void aplicarDatos(Producto producto, ProductoRequestDTO dto) {
        Categoria categoria = categoriaRepository.findById(dto.getCategoriaId().trim())
                .orElseThrow(() -> new SolicitudInvalidaException("La categoría indicada no existe.",
                        Map.of("categoriaId", "Selecciona una categoría válida.")));

        Integer oferta = (dto.getPrecioOferta() != null && dto.getPrecioOferta() > 0) ? dto.getPrecioOferta() : null;
        if (oferta != null && oferta >= dto.getPrecio()) {
            throw new SolicitudInvalidaException(MENSAJE_REVISAR,
                    Map.of("precioOferta", "El precio oferta debe ser menor que el precio normal."));
        }

        String imagen = textoOnull(dto.getImagen());

        producto.setNombre(dto.getNombre().trim());
        producto.setCategoria(categoria);
        producto.setPrecio(dto.getPrecio());
        producto.setPrecioOferta(oferta);
        producto.setImagen(imagen == null ? IMAGEN_POR_DEFECTO : imagen);
        producto.setDescripcion(dto.getDescripcion() == null ? "" : dto.getDescripcion().trim());
        producto.setStock(dto.getStock());
        producto.setStockCritico(dto.getStockCritico() == null ? STOCK_CRITICO_POR_DEFECTO : dto.getStockCritico());
    }

    // ═══════════════════════════════════════
    // CATEGORIA
    // ═══════════════════════════════════════

    @Transactional(readOnly = true)
    public List<CategoriaResponseDTO> listarCategorias() {
        return categoriaRepository.findAll(Sort.by("nombre")).stream()
                .map(this::toCategoriaDTO)
                .toList();
    }

    @Transactional(readOnly = true)
    public CategoriaResponseDTO buscarCategoriaPorId(String id) {
        return categoriaRepository.findById(id)
                .map(this::toCategoriaDTO)
                .orElseThrow(() -> new ResourceNotFoundException("Categoría no encontrada: " + id));
    }

    @Transactional
    public CategoriaResponseDTO crearCategoria(CategoriaRequestDTO dto) {
        String nombre = dto.getNombre().trim();
        if (categoriaRepository.existsByNombreIgnoreCase(nombre)) {
            throw new ConflictException("Ya existe una categoría con ese nombre.", Map.of("nombre", "Nombre repetido."));
        }

        Categoria categoria = new Categoria();
        categoria.setId(generarIdCategoria(nombre));
        categoria.setNombre(nombre);
        categoria.setImagen(textoOnull(dto.getImagen()));

        Categoria guardada = categoriaRepository.save(categoria);
        log.info("[ProductosService] Categoria creada id={}", guardada.getId());
        return toCategoriaDTO(guardada);
    }

    @Transactional
    public CategoriaResponseDTO actualizarCategoria(String id, CategoriaRequestDTO dto) {
        Categoria categoria = categoriaRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Categoría no encontrada: " + id));

        String nombre = dto.getNombre().trim();
        if (categoriaRepository.existsByNombreIgnoreCaseAndIdNot(nombre, id)) {
            throw new ConflictException("Ya existe una categoría con ese nombre.", Map.of("nombre", "Nombre repetido."));
        }

        categoria.setNombre(nombre);
        categoria.setImagen(textoOnull(dto.getImagen()));
        return toCategoriaDTO(categoriaRepository.save(categoria));
    }

    @Transactional
    public void eliminarCategoria(String id) {
        if (!categoriaRepository.existsById(id)) {
            throw new ResourceNotFoundException("Categoría no encontrada: " + id);
        }
        long asociados = productoRepository.countByCategoria_Id(id);
        if (asociados > 0) {
            throw new ConflictException("No se puede eliminar: tiene " + asociados + " producto(s) asociado(s).");
        }
        categoriaRepository.deleteById(id);
        log.info("[ProductosService] Categoria eliminada id={}", id);
    }

    /** El id de la categoria es un slug del nombre (igual que crearSlug en el front). */
    private String generarIdCategoria(String nombre) {
        String base = crearSlug(nombre);
        if (base.isEmpty()) base = "categoria";
        String candidato = base;
        int sufijo = 2;
        while (categoriaRepository.existsById(candidato)) {
            candidato = base + "-" + sufijo++;
        }
        return candidato;
    }
}
