package dev.igorlima.figurinhas.segment

import android.content.Context
import android.graphics.Bitmap
import com.google.android.gms.common.moduleinstall.ModuleInstall
import com.google.android.gms.common.moduleinstall.ModuleInstallRequest
import com.google.mlkit.common.MlKitException
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.subject.SubjectSegmentation
import com.google.mlkit.vision.segmentation.subject.SubjectSegmenterOptions
import dev.igorlima.figurinhas.sticker.opaqueBounds
import kotlinx.coroutines.tasks.await

/** O modelo de recorte ainda está sendo baixado pelo Google Play Services. */
class ModelNotReadyException : Exception()

interface SubjectCutter {
    /** Primeiro plano com fundo transparente, do mesmo tamanho da entrada; `null` se não achar nada. */
    suspend fun cut(bitmap: Bitmap): Bitmap?
}

class MlKitSubjectCutter : SubjectCutter {
    /**
     * Pede ao Google Play Services para baixar o modelo já. Quem instala pelo APK não ganha o
     * download automático da Play Store, então sem isto ele só começaria na primeira foto.
     */
    fun pedirModelo(context: Context) {
        ModuleInstall.getClient(context)
            .installModules(ModuleInstallRequest.newBuilder().addApi(segmenter).build())
    }

    private val segmenter by lazy {
        SubjectSegmentation.getClient(
            SubjectSegmenterOptions.Builder().enableForegroundBitmap().build()
        )
    }

    override suspend fun cut(bitmap: Bitmap): Bitmap? {
        val result = try {
            segmenter.process(InputImage.fromBitmap(bitmap, 0)).await()
        } catch (e: MlKitException) {
            if (e.errorCode == MlKitException.UNAVAILABLE) throw ModelNotReadyException()
            throw e
        }
        val foreground = result.foregroundBitmap ?: return null
        return if (opaqueBounds(foreground) == null) null else foreground
    }
}
