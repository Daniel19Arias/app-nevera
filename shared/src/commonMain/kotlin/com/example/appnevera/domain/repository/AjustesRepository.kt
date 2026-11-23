package com.example.appnevera.domain.repository

import com.example.appnevera.domain.avisos.ConfigAvisos
import com.example.appnevera.domain.model.Ubicacion
import com.example.appnevera.domain.recetas.RecetaPropia
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/** Ajustes del usuario: presupuesto mensual y dónde guarda cada producto. */
interface AjustesRepository {
    /** Presupuesto mensual en euros, o null si no hay. */
    fun observarPresupuesto(): Flow<Double?>

    /** Dónde suele guardar el usuario cada producto (clave = nombre normalizado, ver `claveUbicacion`). */
    fun observarUbicaciones(): StateFlow<Map<String, Ubicacion>>

    /** Productos que siempre deben haber en casa (nombres tal como los escribió el usuario). */
    fun observarBasicos(): StateFlow<List<String>>

    /** Nombres de las recetas favoritas. */
    fun observarRecetasFavoritas(): StateFlow<List<String>>

    /** Recetas escritas por el usuario. */
    fun observarRecetasPropias(): StateFlow<List<RecetaPropia>>

    /** Plan de comidas de la semana: día (1 = lunes … 7 = domingo) → nombre de receta. */
    fun observarPlan(): StateFlow<Map<Int, String>>

    /** Hora y días de los avisos de caducidad. */
    fun observarAvisos(): StateFlow<ConfigAvisos>

    suspend fun refrescar()

    /** Guarda el presupuesto; null lo quita. */
    suspend fun guardarPresupuesto(euros: Double?)

    /** Recuerda que [clave] se guarda en [ubicacion] (para sugerirlo la próxima vez). */
    suspend fun recordarUbicacion(clave: String, ubicacion: Ubicacion)

    /** Guarda la lista de básicos de casa. */
    suspend fun guardarBasicos(nombres: List<String>)

    /** Guarda las recetas propias. */
    suspend fun guardarRecetasPropias(recetas: List<RecetaPropia>)

    /** Guarda el plan semanal. */
    suspend fun guardarPlan(plan: Map<Int, String>)

    /** Guarda cuándo avisar. */
    suspend fun guardarAvisos(config: ConfigAvisos)

    /** Guarda las recetas favoritas. */
    suspend fun guardarRecetasFavoritas(nombres: List<String>)
}
