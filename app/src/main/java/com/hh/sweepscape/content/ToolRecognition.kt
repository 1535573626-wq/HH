package com.hh.sweepscape.content

import android.content.Context
import android.os.SharedMemory
import com.pico.spatial.ml.securemr.*
import com.pico.spatial.ml.readback.readbackContentSuspend
import kotlinx.coroutines.*

const val CAMERA=android.Manifest.permission.CAMERA
const val TOOL_MODEL="tools_mobilenet.tflite"

enum class Implement(val title:String,val widthCm:Int,val label:Int?) {
    VACUUM("吸尘器",30,883), BROOM("扫把",36,463), WASHER("洗地机",26,null)
}

// The quantized MobileNet V1 release includes background at index zero.
// Reject a plausible-looking tool if any other class is more likely.
fun toolVote(scores:ByteArray):Implement? {
    if(scores.size!=1001) return null
    var first=-1
    var best=-1
    var runnerUp=-1
    for(i in scores.indices) {
        val value=scores[i].toInt() and 255
        if(value>best) { runnerUp=best; best=value; first=i }
        else if(value>runnerUp) runnerUp=value
    }
    if(best<120 || best-runnerUp<40) return null
    return Implement.entries.find { it.label==first }
}

fun toolConsensus(votes:List<Implement?>):Implement? {
    if(votes.size<5) return null
    return votes.filterNotNull().distinct().singleOrNull()?.takeIf { tool->
        tool.label!=null && votes.count { it==tool }*5>=votes.size*3
    }
}

// Execute only on explicit request. Pixels are local to SpatialML. Only class
// scores and a capture timestamp cross into this process. Never save either.
suspend fun classifyImplement(context:Context):Implement?=withContext(Dispatchers.IO) {
    val engine=SpatialMLInstance.create(context.applicationContext)
    while(!engine.ready) delay(80)
    val session=checkNotNull(engine.createSession(SpatialMLSession.InitInfo(224,224,0,0,0)))
    // Handles are reclaimed by the SDK's phantom-reference queue. Only
    // SharedMemory and readback results are caller-owned closeables.
    session.run {
        val resultType=Tensor.MultiDimensionalInitInfo(Tensor.DataType.UINT8,intArrayOf(1,1001),1)
        val stampType=Tensor.MultiDimensionalInitInfo(Tensor.DataType.INT32,intArrayOf(1,1),4)
        val result=newGlobalTensor(resultType)
        val stamp=newGlobalTensor(stampType)
        val graph=newPipeline()
        val out=graph.newPlaceholder(resultType)
        val time=graph.newPlaceholder(stampType)
        val bindings=mapOf(out to result,time to stamp)
        val rgb=graph.newLocalTensor(Tensor.MultiDimensionalInitInfo(Tensor.DataType.UINT8,intArrayOf(224,224),3))
        graph.rectifiedVSTAccess(rgb,null,time,null)
        context.assets.open(TOOL_MODEL).use { stream->
            val bytes=stream.readBytes()
            SharedMemory.create("HouseHeroTools",bytes.size).use { model->
                val buffer=model.mapReadWrite()
                try { buffer.put(bytes) } finally { SharedMemory.unmap(buffer) }
                graph.runModelInference("HouseHeroMobileNetV1",Pipeline.ModelInferenceType.LITE_RT_CPU,model,
                    arrayOf(Pipeline.ModelNodeEncoding("input",rgb)),
                    arrayOf(Pipeline.ModelNodeEncoding("MobilenetV1/Predictions/Reshape_1",out)))
            }
        }
        val samples=mutableListOf<Implement?>()
        var previous:List<Byte>?=null
        for(i in 0 until 10) {
            graph.submit(bindings,null,null)
            delay(160)
            val frame=stamp.readbackContentSuspend().use { value->
                ByteArray(16).also { value.buffer.duplicate().apply { rewind(); get(it) } }.toList()
            }
            if(frame==previous || frame.all { it==0.toByte() }) continue
            previous=frame
            val scores=result.readbackContentSuspend().use { value->
                ByteArray(1001).also { value.buffer.duplicate().apply { rewind(); get(it) } }
            }
            samples+=toolVote(scores)
            if(samples.size==5) break
        }
        toolConsensus(samples)
    }
}
