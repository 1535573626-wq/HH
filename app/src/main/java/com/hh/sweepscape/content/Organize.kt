package com.hh.sweepscape.content

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.unit.dp
import com.pico.spatial.core.ecs.*
import com.pico.spatial.core.ecs.resource.*
import com.pico.spatial.core.math.*
import kotlin.math.*

private val amber=Color(0xFFFFB261)
private val blue=Color(0xFF91DFFF)

fun DrawScope.drawComparison(s:Session,f:Surface) {
    val a=s.arrangement
    val change=a.change
    val origin=s.room.origin
    fun at(p:Point)=Offset(((p.x+origin.x-f.x)/f.width+.5f)*size.width,((p.z+origin.z-f.z)/f.depth+.5f)*size.height)
    fun outline(item:Footprint,color:Color,dotted:Boolean) {
        val w=item.w*size.width/f.width
        val d=item.d*size.height/f.depth
        val point=at(item.center)-Offset(w,d)/2f
        val stroke=Stroke(size.minDimension*.011f,pathEffect=if(dotted) PathEffect.dashPathEffect(floatArrayOf(10f,6f)) else null)
        drawRect(color.copy(.23f),point,Size(w,d))
        drawRect(color,point,Size(w,d),style=stroke)
    }
    if(!a.confirmed && a.fits) a.aligned?.items?.forEach { outline(it,blue,true) }
    change?.now?.let { outline(it,amber,false) }
    change?.before?.let { outline(it,blue,true) }
    if(change?.kind==Difference.MOVED && change.guideProblem(origin,a.current?.items.orEmpty())==null) {
        val from=at(change.now!!.center)
        val to=at(change.before!!.center)
        val v=to-from
        val n=v/max(1f,v.getDistance())
        drawLine(Color.White,from,to,3f)
        for(sign in listOf(-1,1))
            drawLine(Color.White,to,to-n*12f+Offset(-n.y,n.x)*(sign*7f),3f)
    }
    s.selection?.let { outline(Footprint(Area.CHAIR,it.x-origin.x,it.z-origin.z,it.width,it.depth,it.y),amber,true) }
}

// The world guide uses the measured footprint, never a design-mode proxy.
@Composable
fun ReturnGuide(s:Session,parent:Entity) {
    val a=s.arrangement
    val dest=a.target ?: return
    val f=s.room.origin
    val box=dest.surface(f)
    if(a.change?.guideProblem(f,a.current?.items.orEmpty())!=null || s.coverage>50) return
    DisposableEffect(parent,dest) {
        val root=Entity()
        parent.addChild(root)
        val shape=MeshResource.createBox(Vector3(1f,1f,1f))
        val line=UnlitMaterial.create().apply { setBaseColor(Color4(.32f,.77f,1f,1f)) }
        val fill=UnlitMaterial.create(BlendingMode.TRANSPARENT).apply {
            setBaseColor(Color4(.31f,.75f,1f,1f))
            setOpacity(.16f)
        }
        val now=a.change!!.now!!.surface(f)
        val warm=UnlitMaterial.create().apply { setBaseColor(Color4(1f,.48f,.06f,1f)) }
        fun marker(x:Float,z:Float,w:Float,d:Float) {
            val part=ModelEntity(shape,warm)
            part.components[TransformComponent::class.java]!!.apply {
                setScaleVector(Vector3(w,.024f,d))
                setPosition(Vector3(x,f.y+.046f,z))
            }
            root.addChild(part)
        }
        for(sign in listOf(-1,1)) {
            marker(now.x+now.width*sign/2,now.z,.022f,now.depth)
            marker(now.x,now.z+now.depth*sign/2,now.width,.022f)
        }
        val steps=(hypot(now.x-box.x,now.z-box.z)/.10f).toInt().coerceIn(2,45)
        for(i in 1 until steps) {
            val t=i.toFloat()/steps
            marker(now.x+(box.x-now.x)*t,now.z+(box.z-now.z)*t,.04f,.04f)
        }
        val w=box.width
        val d=box.depth
        val h=dest.h.coerceIn(.30f,1.55f)
        fun edge(x:Float,y:Float,z:Float,width:Float,height:Float,depth:Float,solid:Boolean=true) {
            val piece=ModelEntity(shape,if(solid) line else fill)
            piece.components[TransformComponent::class.java]!!.apply {
                setScaleVector(Vector3(width,height,depth))
                setPosition(Vector3(box.x+x,f.y+.025f+y,box.z+z))
            }
            root.addChild(piece)
        }
        edge(0f,h/2,0f,w,h,d,false)
        for(i in listOf(-1,1)) {
            for(y in listOf(0f,h)) {
                edge(0f,y,i*d/2,w,.012f,.012f)
                edge(i*w/2,y,0f,.012f,.012f,d)
            }
            for(j in listOf(-1,1)) edge(i*w/2,h/2,j*d/2,.012f,h,.012f)
        }
        onDispose { root.destroy(); line.close(); fill.close(); warm.close(); shape.close() }
    }
}

@Composable
fun Organize(s:Session) {
    val a=s.arrangement
    val plan=a.current ?: return
    val comparison=a.comparison
    val change=a.change
    Row(Modifier.fillMaxWidth().height(408.dp),horizontalArrangement=Arrangement.spacedBy(34.dp),verticalAlignment=Alignment.CenterVertically) {
        Column(horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(12.dp)) {
            Field(s,Area.FLOOR,Modifier.size(382.dp,326.dp).clip(RoundedCornerShape(28.dp)),true)
            Label(if(a.example) "示例对比   ·   不保存数据" else "本次扫描   ·   ${plan.items.size} 件家具",18,sub)
        }
        Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(18.dp)) {
            when {
                a.annotation!=null -> {
                    Label("在图上框出家具",28,Color.White,true)
                    Label("选择类型，再拖动左图标记实际占地。",18,sub)
                    Area.entries.filter { it.movable }.chunked(3).forEach { group->
                        Strip { group.forEach { kind->Chip(kind.title,kind==a.annotation) { a.annotation=kind } } }
                    }
                    Chip("取消标记") { a.annotation=null; s.selection=null }
                }
                a.ideal==null -> {
                    Label("留下家的理想布局",30,Color.White,true)
                    Label(if(plan.items.isEmpty()) "没识别到家具，可以补标或重新扫描。" else "核对地图，确认现在是你想保留的布局。",19,sub)
                    Label("未发现明显离排椅子。可在设计中指定整理目标。",18,sub)
                    Strip {
                        if(plan.items.isNotEmpty()) Chip("保存理想房间",true) { s.saveIdeal() }
                        if(s.simulatedDevice) Chip("演练归位") { a.sample(s.room) }
                    }
                }
                !a.confirmed -> {
                    Label(if(a.fits) "核对房间朝向" else "房间尺寸不一致",28,Color.White,true)
                    Label(if(a.fits) "蓝色虚线是原位。请确认房间和朝向一致。" else "尝试旋转原图或重新扫描完整地面。",18,sub)
                    Strip {
                        Chip("旋转 90°") { a.rotate() }
                        if(a.fits) Chip("同一房间与朝向",true) { a.confirm() }
                    }
                }
                comparison!=null -> {
                    if(change==null) {
                        Label(if(a.restored>0) "已归位 ${a.restored} 件" else "布局与理想房间一致",28,accent,true)
                        Label("已对照 ${comparison.inPlace.size} 件家具",19,sub)
                    } else {
                        Label((if(a.inferred) "疑似椅子未推回  ·  建议" else "变化")+"   ${a.index+1} / ${comparison.changes.size}",18,sub,true)
                        Label(change.title+"   "+when(change.kind) {
                            Difference.MOVED -> "偏移约 ${(change.before!!.center.distance(change.now!!.center)*100).roundToInt()} cm"
                            Difference.EXTRA -> "本次新发现"
                            Difference.UNSEEN -> "这次没有扫到"
                            Difference.UNCERTAIN -> "同类位置待核对"
                        },28,Color.White,true)
                        val problem=change.guideProblem(s.room.origin,plan.items)
                        Label(problem ?: when(change.kind) {
                            Difference.MOVED -> if(a.inferred) "按同排椅子建议，先确认目标空闲。" else "橙色为当前位置，蓝色虚线框为目标。"
                            Difference.EXTRA -> "请确认是否保留当前布局。"
                            Difference.UNSEEN -> "可能被遮挡。请看向原位再复扫。"
                            Difference.UNCERTAIN -> "暂不引导移动，请核对原位并复扫。"
                        },18,sub)
                        Strip {
                            if(change.kind==Difference.MOVED && problem==null) Chip(if(a.inferred) "查看建议位置" else "查看原位",true) { s.compact=true }
                            if(comparison.changes.size>1) Chip("下一处") { a.index=(a.index+1)%comparison.changes.size }
                        }
                    }
                    if(a.restored>0) Chip("完成整理",true) { s.finishSorting() }
                }
            }
            if(a.annotation==null) {
                Strip {
                    Chip(if(a.example) "模拟归位复扫" else if(a.ideal==null) "重新扫描" else "复扫验证") { s.rescanArrangement() }
                    if(!a.example) Chip("补标家具") { a.annotation=Area.CHAIR }
                    if(a.marks.isNotEmpty()) Chip("撤销") { a.undo() }
                }
                if(a.ideal!=null && plan.items.isNotEmpty() && !a.example)
                    Chip("保留新布局") { s.dialog=Dialog.REPLACE_IDEAL }
                if(a.example) Chip("回到大厅") { s.changePage(Page.LOBBY) }
            }
        }
    }
}
