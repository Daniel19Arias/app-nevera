package com.example.appnevera.domain.model

/** Días que dura un producto una vez abierto, según su categoría (estimación prudente). */
fun diasTrasAbrir(categoria: Categoria): Int = when (categoria) {
    Categoria.PESCADO -> 1
    Categoria.CARNE -> 2
    Categoria.CONGELADOS -> 2
    Categoria.LACTEOS -> 4
    Categoria.SALSAS -> 5
    Categoria.FRUTA, Categoria.VERDURA, Categoria.BEBIDAS, Categoria.OTROS -> 3
}

const val DIAS_SOBRAS_POR_DEFECTO = 3
const val MAX_DIAS_SOBRAS = 7
