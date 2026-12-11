package com.robertoferrando.avisoparada

/**
 * Paradas oficiales de la línea L3 Castelló de la Plana – Almassora (HICID),
 * en el orden del recorrido. Fuente: datos abiertos GTFS de autobuses interurbanos
 * de la Generalitat Valenciana (gvinterbus.gva.es/estatico/gtfs.zip), consultado el 11/12/2026.
 */
object Paradas {

    /** Sentido Castelló → Almassora (para «Vuelvo a casa»). */
    val haciaAlmassora: List<Parada> = listOf(
        Parada(39.9839309901, -0.0355372777, "Pl. Jutge Borrull, 30"),
        Parada(39.9796302247, -0.0386844741, "Av. Casalduch - Carmelitas"),
        Parada(39.979213, -0.044007, "Av. València, 26"),
        Parada(39.976892, -0.047278, "Av. València, 53 front"),
        Parada(39.974741, -0.050176, "Av. València, 110"),
        Parada(39.972221146, -0.0508036999, "Diari Mediterràneo"),
        Parada(39.971462999, -0.050498, "Av. Casalduch, 140 - C. Alcalà de Xivert"),
        Parada(39.963650999, -0.055002, "Ctra. Almassora, CV-18 0+130"),
        Parada(39.961031999, -0.056144, "Ctra. Almassora, CV-18 0+440"),
        Parada(39.959164999, -0.057126, "Ctra. Almassora - camí S. Bernardo"),
        Parada(39.956620951, -0.0584188209, "Grup Perpetuo Socorro"),
        Parada(39.9546552843, -0.0584872208, "Av. Castelló 237"),
        Parada(39.952237999, -0.059249, "C. San Fernando 105"),
        Parada(39.949316999, -0.060205, "C. San Fernando - cantonada Constitució"),
        Parada(39.951088999, -0.064729, "C. Constitució - Col·legi Errando Vilar"),
        Parada(39.9510888266, -0.0672036007, "Boqueras, 107"),
        Parada(39.950311999, -0.068893, "Boqueras - encreuament c. Caridad"),
        Parada(39.948750999, -0.071313, "C. L'Alcora 215"),
        Parada(39.946753999, -0.068905, "C. L'Alcora 177"),
        Parada(39.944787999, -0.066321, "C. L'Alcora 85"),
        Parada(39.943417999, -0.063114, "C. Trinidad - Caixa Rural"),
        Parada(39.946374999, -0.060729, "Pl. Santa Isabel")
    )

    /** Sentido Almassora → Castelló (para «Voy a entrenar»). */
    val haciaCastello: List<Parada> = listOf(
        Parada(39.946374999, -0.060729, "Pl. Santa Isabel"),
        Parada(39.949243, -0.059452, "Av. Castelló 1"),
        Parada(39.95206769, -0.05888765, "Av. Castelló - rotonda"),
        Parada(39.957231, -0.057691, "Grup Santa Teresa - rotonda"),
        Parada(39.961416999, -0.055718, "Ctra. Almassora - front camí S. Bernardo"),
        Parada(39.963867999, -0.054688, "Ctra. Almassora, CV-18 0+100"),
        Parada(39.966326999, -0.053599, "Ctra. Almassora - Renault"),
        Parada(39.971188999, -0.050358, "Av. Casalduch, front 140 - C. Alcalà de Xivert"),
        Parada(39.972385999, -0.050646, "Front Diari Mediterràneo"),
        Parada(39.974682, -0.04994, "Av. València, 83"),
        Parada(39.976703, -0.04713, "Av. València, 53"),
        Parada(39.979129999, -0.04312, "Av. Burriana 4"),
        Parada(39.9769658354, -0.0370484466, "Av. Chatellerault - Censal"),
        Parada(39.9772868459, -0.0320319374, "Pl. Ferran el Catòlic"),
        Parada(39.98279206, -0.0299494218, "Av. Germans Bou 33"),
        Parada(39.9839309901, -0.0355372777, "Pl. Jutge Borrull, 30")
    )

    fun de(r: Ruta): List<Parada> = when (r) {
        Ruta.A_CASTELLON -> haciaCastello
        Ruta.A_CASA -> haciaAlmassora
    }
}
