package com.hh.sweepscape.content

import android.content.SharedPreferences
import androidx.core.content.edit
import java.time.LocalDate
import java.time.MonthDay

enum class Glove(val title:String, val tint:Long, val level:Int) {
    MINT("薄荷",0xFF68F7CC,1), SKY("极光",0xFF78BEFF,2),
    GOLD("日耀",0xFFFFD266,4), PUMPKIN("南瓜夜",0xFFFF8946,0),
    SNOW("初雪",0xFFA3EDFF,0), CORAL("珊瑚",0xFFFF6979,1)
}

enum class Festival(val date:MonthDay,val title:String,val glove:Glove) {
    HALLOWEEN(MonthDay.of(10,31),"万圣节",Glove.PUMPKIN),
    CHRISTMAS(MonthDay.of(12,25),"圣诞节",Glove.SNOW);

    companion object {
        fun on(day:LocalDate)=entries.find { it.date==MonthDay.from(day) }
    }
}

data class Hero(
    val id:Int, val name:String, val face:Int,
    val weight:Int=65, val xp:Int=0, val glove:Glove=Glove.MINT,
    val gifts:Set<String> = emptySet(), val welcomed:String="",
    val records:List<String> = emptyList(), val cleaned:Int=0, val sorted:Int=0,
    val streak:Int=0, val lastDay:Long=-1, val recent:List<Long> = emptyList(),
    val activity:List<ActivityDay> = emptyList(), val weeklyMinutes:Int=30
) {
    val level get()=1+xp/100
    fun owns(g:Glove)=g.level in 1..level || g.name in gifts
    fun week(day:LocalDate)=recent.count { it in (day.toEpochDay()-6)..day.toEpochDay() }
    fun enter(day:LocalDate):Hero {
        val gift=Festival.on(day)?.glove ?: return this
        return copy(gifts=gifts+gift.name,welcomed=day.toString())
    }
    fun record(day:LocalDate,line:String,points:Int,real:Boolean=false,items:Int=0):Hero {
        val d=day.toEpochDay()
        val updated=copy(xp=xp+points,sorted=sorted+items,records=(listOf("$day    $line")+records).take(30))
        if(!real) return updated
        return updated.copy(cleaned=cleaned+1,lastDay=d,
            streak=when(lastDay) { d->streak; d-1->streak+1; else->1 },
            recent=recent.filter { it in d-6..d }+d)
    }
}

// Only local player data is persisted. Room geometry belongs to the current tracking origin.
class Profiles(private val prefs:SharedPreferences) {
    fun all()=List(prefs.getInt("heroes",0)) { i->
        val k="hero.$i."
        fun text(key:String)=prefs.getString(k+key,"").orEmpty()
        fun number(key:String,default:Int=0)=prefs.getInt(k+key,default)
        Hero(i,text("name"),number("face").coerceIn(0,3),number("kg",65).coerceIn(30,200),number("xp"),
            Glove.entries.find { it.name==text("glove") } ?: Glove.MINT,
            prefs.getStringSet(k+"gifts",emptySet()).orEmpty().toSet(),text("welcome"),
            text("records").lines().filter { it.isNotBlank() },number("cleaned"),number("sorted"),
            number("streak"),prefs.getLong(k+"last",-1),text("recent").split(",").mapNotNull { it.toLongOrNull() },
            text("activity").lines().mapNotNull(ActivityDay::read),number("goal",30).coerceIn(5,300))
    }
    fun save(h:Hero) {
        val k="hero.${h.id}."
        prefs.edit {
            putInt("heroes",maxOf(h.id+1,prefs.getInt("heroes",0)))
            putString(k+"name",h.name)
            putInt(k+"face",h.face)
            putInt(k+"kg",h.weight)
            putInt(k+"xp",h.xp)
            putString(k+"glove",h.glove.name)
            putStringSet(k+"gifts",h.gifts)
            putString(k+"welcome",h.welcomed)
            putString(k+"records",h.records.joinToString("\n"))
            putInt(k+"cleaned",h.cleaned)
            putInt(k+"sorted",h.sorted)
            putInt(k+"streak",h.streak)
            putLong(k+"last",h.lastDay)
            putString(k+"recent",h.recent.joinToString(","))
            putString(k+"activity",h.activity.joinToString("\n") { it.encode() })
            putInt(k+"goal",h.weeklyMinutes)
        }
    }
}
