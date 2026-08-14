package com.example.arcanomovil.data

enum class Rol {
    Administrador,
    Despachador,
    Operador
}

data class Usuario(
    val id: String,
    val nombre: String,
    val correo: String,
    val password: String,
    val rol: Rol,
    val activo: Boolean = true
) {
    fun iniciales(): String {
        val parts = nombre.trim().split(" ").filter { it.isNotBlank() }
        return when {
            parts.size >= 2 -> "${parts[0].first().uppercaseChar()}${parts[1].first().uppercaseChar()}"
            parts.isNotEmpty() -> parts[0].take(2).uppercase()
            else -> "?"
        }
    }
}

enum class EstadoMesa {
    Disponible,
    Ocupada,
    Reservada
}

data class Mesa(
    val id: String,
    val numero: Int,
    val estado: EstadoMesa
)

enum class EstadoOrdenPhone {
    Pendiente,
    EnPreparacion,
    Listo,
    Recogida,
    Entregado,
    Pagado,
    Cancelado
}

data class LineaOrden(
    val cantidad: Int,
    val nombre: String,
    val precioUnitario: Double
) {
    fun subtotal(): Double = cantidad * precioUnitario
}

data class ProductoMenu(
    val id: String,
    val nombre: String,
    val precio: Double
)

enum class MetodoPago {
    Efectivo,
    Tarjeta
}

data class OrdenPhone(
    val id: String,
    val numeroOrden: Int,
    val mesa: Int,
    val personas: Int,
    val estado: EstadoOrdenPhone,
    val total: Double,
    val fecha: String,
    val hora: String,
    val productos: List<LineaOrden>
)

// =================================================================
// MODELOS PARA LA API
// =================================================================

data class HistorialPedidoResponseDto(
    val pedidoId: Int,
    val nombreMesero: String,
    val fecha: String,
    val estado: String,
    val productos: List<String>,
    val numeroMesa: Int? = null,
    val total: Double = 0.0
)

data class OrdenSalonGestionDto(
    val idPedido: Int,
    val estado: String,
    val total: Double,
    val creado: String,
    val numeroMesa: Int?,
    val operadorNombre: String?,
    val productos: List<String>
)

data class OrdenSalonEstadoDto(
    val estado: String
)

data class MesaDto(
    val idMesa: Int,
    val numero: Int,
    val estado: String
)

data class ProductoDto(
    val id: Int,
    val nombre: String,
    val descripcion: String?,
    val ingredientes: String?,
    val imagenURL: String?,
    val precio: Double,
    val categoriaNombre: String?
)

data class OrdenSalonLineaCrearDto(
    val productoId: Int,
    val cantidad: Int,
    val tamanoPizzaId: Int? = null
)

data class OrdenSalonCrearDto(
    val mesaId: Int,
    val lineas: List<OrdenSalonLineaCrearDto>
)

data class OrdenSalonLineaDto(
    val idPedidoItem: Int,
    val productoNombre: String,
    val cantidad: Int,
    val precioUnitario: Double,
    val tamanoNombre: String?
)

data class OrdenSalonDetalleDto(
    val idPedido: Int,
    val estado: String,
    val subtotal: Double,
    val impuestos: Double,
    val total: Double,
    val creado: String,
    val mesaId: Int?,
    val numeroMesa: Int?,
    val operadorId: Int?,
    val operadorNombre: String?,
    val metodoPago: String?,
    val lineas: List<OrdenSalonLineaDto>
)

data class OrdenSalonListaDto(
    val idPedido: Int,
    val estado: String,
    val total: Double,
    val creado: String,
    val mesaId: Int?,
    val numeroMesa: Int?,
    val operadorId: Int?,
    val operadorNombre: String?
)

data class MesaCobroPendienteDto(
    val mesaId: Int,
    val numeroMesa: Int,
    val total: Double
)

data class CuentaMesaLineaDto(
    val idPedido: Int,
    val productoNombre: String,
    val cantidad: Int,
    val precioUnitario: Double,
    val subtotal: Double
)

data class CuentaMesaDto(
    val mesaId: Int,
    val numeroMesa: Int,
    val estadoMesa: String,
    val pedidoIds: List<Int>,
    val lineas: List<CuentaMesaLineaDto>,
    val total: Double
)

data class CerrarMesaDto(
    val metodoPago: String
)