package com.example.arcanowear.data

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
