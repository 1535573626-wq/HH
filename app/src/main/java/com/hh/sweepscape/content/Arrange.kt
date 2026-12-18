package com.hh.sweepscape.content

import android.content.SharedPreferences
import androidx.core.content.edit
import androidx.compose.runtime.*
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.*

// Object footprints are floor-relative. No raw mesh, image or tracking-frame origin is stored.
data class Footprint(val area:Area,val x:Float,val z:Float,val w:Float,val d:Float,val h:Float) {
    val center get()=Point(x,z)
    fun rotated()=copy(x=-z,z=x,w=d,d=w)
    fun surface(f:Surface)=Surface(area,x+f.x,f.y+h,z+f.z,w,d)
    fun compatible(b:Footprint):Boolean {
        fun near(x:Float,y:Float)=abs(x-y)<=max(.13f,max(x,y)*.24f)
        return area==b.area && near(min(w,d),min(b.w,b.d)) && near(max(w,d),max(b.w,b.d))
    }
}

data class Blueprint(val width:Float,val depth:Float,val items:List<Footprint>,val markers:List<Footprint>) {
    companion object {
        fun capture(room:Room):Blueprint {
            val f=room.origin
            fun relative(s:Surface)=Footprint(s.area,s.x-f.x,s.z-f.z,s.width,s.depth,s.y-f.y)
            return Blueprint(f.width,f.depth,room.furniture.map(::relative),
                room.surfaces.filter { it.area==Area.DOOR || it.area==Area.WINDOW }.map(::relative))
        }
    }
    fun rotated()=Blueprint(depth,width,items.map { it.rotated() },markers.map { it.rotated() })
    fun fits(b:Blueprint)=abs(width-b.width)<.26f && abs(depth-b.depth)<.26f
    // Only auto-align when a static landmark supports a single orientation.
    fun alignment(b:Blueprint):Int? {
        val candidates=(0..3).filter { n->
            val a=turns(n)
            val pairs=a.markers.mapNotNull { m->b.markers.find { it.area==m.area }?.let { m to it } }
            a.fits(b) && pairs.isNotEmpty() && pairs.all { (m,k)->m.center.distance(k.center)<.24f }
        }
        return candidates.singleOrNull()
    }
    fun turns(n:Int):Blueprint {
        var result=this
        repeat(n) { result=result.rotated() }
        return result
    }
}

enum class Difference { MOVED, UNSEEN, EXTRA, UNCERTAIN }
data class Change(val kind:Difference,val index:Int,val before:Footprint?,val now:Footprint?) {
    val title get()=when((before ?: now)!!.area) { Area.TABLE -> "桌子"; else -> (before ?: now)!!.area.title }

    fun guideProblem(floor:Surface,items:List<Footprint>):String? {
        val dest=before ?: return null
        if(kind!=Difference.MOVED) return null
        if(!dest.surface(floor).fitsInside(floor,emptyList())) return "原位地面不完整，请看向那里复扫。"
        if(items.any { other -> other!=now && abs(dest.x-other.x)<(dest.w+other.w)/2 &&
            abs(dest.z-other.z)<(dest.d+other.d)/2 }) return "原位可能被占用，请先核对并复扫。"
        return null
    }
}
data class Comparison(val changes:List<Change>,val inPlace:Set<Int>)

fun compareRoom(ideal:Blueprint,current:Blueprint):Comparison {
    require(ideal.fits(current))
    val open=current.items.indices.toMutableSet()
    val stable=mutableSetOf<Int>()
    val changes=mutableListOf<Change>()
    // Reserve in-place pieces first. A moved chair must never steal its stationary neighbour.
    fun candidates(i:Int)=open.filter { ideal.items[i].compatible(current.items[it]) }
        .sortedBy { ideal.items[i].center.distance(current.items[it].center) }
    fun distance(i:Int,j:Int)=ideal.items[i].center.distance(current.items[j].center)
    val ordered=ideal.items.indices.sortedBy { i->candidates(i).firstOrNull()?.let { distance(i,it) } ?: Float.MAX_VALUE }
    for(i in ordered) {
        val j=candidates(i).firstOrNull() ?: continue
        if(distance(i,j)<=.24f) { stable+=i; open-=j }
    }
    val unresolved=ideal.items.indices.filterNot { it in stable }.toMutableSet()
    // Within a complete row, require a clear nearest neighbour in BOTH directions.
    // Missing chairs or a tie must not cause an instruction to move a real object.
    val seats=unresolved.filter { ideal.items[it].area==Area.CHAIR }
    if(seats.size>1 && seats.size==open.count { current.items[it].area==Area.CHAIR }) {
        val pairs=seats.mapNotNull { i->
            val j=candidates(i).firstOrNull() ?: return@mapNotNull null
            val dist=distance(i,j)
            if(dist>.75f || candidates(i).drop(1).any { distance(i,it)<dist+.27f } ||
                seats.any { it!=i && ideal.items[it].compatible(current.items[j]) && distance(it,j)<dist+.27f })
                null else i to j
        }
        if(pairs.size==seats.size) for((i,j) in pairs) {
            changes+=Change(Difference.MOVED,i,ideal.items[i],current.items[j])
            unresolved-=i
            open-=j
        }
    }
    for(i in unresolved) {
        val old=ideal.items[i]
        val matches=candidates(i)
        val j=matches.firstOrNull()
        when {
            j==null -> changes+=Change(Difference.UNSEEN,i,old,null)
            matches.size>1 || unresolved.any { it!=i && ideal.items[it].compatible(current.items[j]) } ->
                changes+=Change(Difference.UNCERTAIN,i,old,null)
            else -> {
                changes+=Change(Difference.MOVED,i,old,current.items[j])
                open-=j
            }
        }
    }
    for(j in open) {
        val item=current.items[j]
        if(changes.none { it.kind==Difference.UNCERTAIN && it.before!!.compatible(item) })
            changes+=Change(Difference.EXTRA,-1,null,item)
    }
    return Comparison(changes.sortedBy { it.kind.ordinal },stable)
}

class IdealStore(private val prefs:SharedPreferences) {
    var slot=0
        set(value) { require(value in 0..2); field=value }
    private fun key(id:Int)="hero.$id.ideal.v1"+if(slot==0) "" else ".${slot+1}"
    fun save(id:Int,plan:Blueprint) {
        fun array(items:List<Footprint>)=JSONArray().apply {
            items.forEach { put(JSONArray(listOf(it.area.name,it.x,it.z,it.w,it.d,it.h))) }
        }
        val json=JSONObject().put("w",plan.width).put("d",plan.depth)
            .put("objects",array(plan.items)).put("landmarks",array(plan.markers))
        prefs.edit { putString(key(id),json.toString()) }
    }
    fun load(id:Int):Blueprint? {
        val raw=prefs.getString(key(id),null) ?: return null
        return runCatching {
            val json=JSONObject(raw)
            fun array(name:String):List<Footprint> {
                val items=json.getJSONArray(name)
                return List(items.length()) { i->
                    val v=items.getJSONArray(i)
                    fun at(k:Int)=v.getDouble(k).toFloat()
                    Footprint(Area.valueOf(v.getString(0)),at(1),at(2),at(3),at(4),at(5))
                }
            }
            Blueprint(json.getDouble("w").toFloat(),json.getDouble("d").toFloat(),array("objects"),array("landmarks"))
        }.getOrNull()
    }
}

class RoomComparison(private val store:IdealStore) {
    var ideal by mutableStateOf<Blueprint?>(null)
        private set
    var current by mutableStateOf<Blueprint?>(null)
        private set
    var inferred by mutableStateOf(false)
        private set
    var example by mutableStateOf(false)
        private set
    var comparison by mutableStateOf<Comparison?>(null)
        private set
    var index by mutableIntStateOf(0)
    var rotation by mutableIntStateOf(0)
        private set
    var confirmed by mutableStateOf(false)
        private set
    private var priorMoved=emptySet<Int>()
    private var returned=emptySet<Int>()
    var restored by mutableIntStateOf(0)
        private set
    val change get()=comparison?.changes?.getOrNull(index)
    val target get()=change?.takeIf { it.kind==Difference.MOVED }?.before
    val aligned get()=ideal?.turns(rotation)
    val fits get()=current?.let { aligned?.fits(it) }==true
    var annotation by mutableStateOf<Area?>(null)
    var marks by mutableStateOf(emptyList<Footprint>())
        private set

    fun begin(id:Int,slot:Int=0) {
        store.slot=slot
        ideal=store.load(id)
        current=null
        example=false
        inferred=false
        resetProgress()
    }
    private fun resetProgress() {
        comparison=null
        priorMoved=emptySet()
        returned=emptySet()
        restored=0
        annotation=null
        marks=emptyList()
        confirmed=false
        index=0
    }
    fun sample(room:Room) {
        resetProgress()
        example=true
        val base=Blueprint.capture(room)
        inferred=false
        // Find two free footprints in this scan so the rehearsal can show
        // an actual destination even in a room containing a bed or table.
        val f=room.origin
        val seats=buildList {
            for(z in -4..4) for(x in -4..4) {
                val seat=Footprint(Area.CHAIR,x*f.width/10,z*f.depth/10,.56f,.56f,.88f)
                if(seat.surface(f).fitsInside(f,room.furniture)) add(seat)
            }
        }
        val target=seats.minByOrNull { it.center.distance(Point(-.6f,-.7f)) }
            ?: Footprint(Area.CHAIR,0f,0f,.56f,.56f,.88f)
        val moved=seats.filter { it.center.distance(target.center)>.8f }
            .minByOrNull { it.center.distance(Point(.5f,.83f)) } ?: target.copy(z=target.z+.9f)
        ideal=base.copy(items=listOf(target)+base.items)
        receive(base.copy(items=listOf(moved)+base.items))
        confirm()
    }
    fun inspect(room:Room) {
        val plan=Blueprint.capture(room)
        val proposed=if(ideal==null && !room.demo) plan.suggestTidy(room.origin) else null
        if(proposed!=null) { ideal=proposed; inferred=true }
        receive(plan)
        // Both plans share this exact scan. Re-scans must be aligned again.
        if(proposed!=null) confirm()
    }
    fun receive(plan:Blueprint) {
        current=plan
        comparison=null
        annotation=null
        marks=emptyList()
        index=0
        val match=ideal?.alignment(plan)
        rotation=match ?: 0
        confirmed=false
        if(match!=null) confirm()
    }
    fun rotate() { rotation=(rotation+1)%4 }
    fun confirm() {
        if(!fits) return
        confirmed=true
        refresh()
    }
    private fun refresh() {
        index=0
        if(!confirmed || !fits) return
        val c=compareRoom(aligned!!,current!!)
        // Only a later scan can verify a return. Drawing a box cannot grant credit.
        if(marks.isEmpty()) {
            val moved=c.changes.filter { it.kind==Difference.MOVED }.map { it.index }
            returned=(returned-moved.toSet())+(priorMoved intersect c.inPlace)
            restored=returned.size
            priorMoved=priorMoved+moved
        }
        comparison=c
    }
    fun mark(box:Surface,f:Surface) {
        val kind=annotation ?: return
        val plan=current ?: return
        val m=Footprint(kind,box.x-f.x,box.z-f.z,box.width,box.depth,.72f)
        if(box.width !in .22f..4.5f || box.depth !in .22f..4.5f || !f.inside(Point(box.x,box.z))) return
        if(plan.items.any { it.center.distance(m.center)<.20f }) return
        marks+=m
        current=plan.copy(items=plan.items+m)
        annotation=null
        refresh()
    }
    fun undo() {
        val plan=current ?: return
        if(marks.isEmpty()) return
        current=plan.copy(items=plan.items.dropLast(1))
        marks=marks.dropLast(1)
        refresh()
    }
    fun save(id:Int) {
        val plan=current ?: return
        if(example || id<0 || plan.items.isEmpty()) return
        store.save(id,plan)
        ideal=plan
        inferred=false
        resetProgress()
        rotation=0
        confirm()
    }
}
