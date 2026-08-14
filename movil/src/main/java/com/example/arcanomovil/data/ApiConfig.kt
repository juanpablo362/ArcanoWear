package com.example.arcanomovil.data

object ApiConfig {
    const val BASE_URL = "https://arcanopizzaapi-ezetgtdugefxcybf.eastus-01.azurewebsites.net"
    const val LOGIN_URL = "$BASE_URL/api/Auth/login"
    const val USUARIOS_URL = "$BASE_URL/api/admin/usuarios"
    const val ADMIN_USUARIOS_URL = "$BASE_URL/api/admin/usuarios"
    const val MESAS_URL = "$BASE_URL/api/Mesas"
    const val SALON_ORDENES_URL = "$BASE_URL/api/Salon/ordenes"
}
