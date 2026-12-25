package com.mobileppgimu.sensor

import com.mobileppgimu.domain.model.MotionSample
import kotlinx.coroutines.flow.Flow

/** İvmeölçer ve jiroskobun ortak sözleşmesi. */
interface MotionSensors {
    val hasAccelerometer: Boolean

    /** Bazı ucuz telefon ve tabletlerde jiroskop yoktur; o zaman yalnızca ivmeölçer kullanılır. */
    val hasGyroscope: Boolean

    /**
     * İki sensörün örnekleri, geliş sırasıyla. Akış dinlenmeye başlayınca sensörler açılır, dinleme bitince
     * kapanır. Hiç sensör yoksa akış boş biter; bu bir hata değildir.
     */
    fun samples(): Flow<MotionSample>
}
