package de.solvex.plansync.data

import java.time.LocalDate
import java.time.DayOfWeek
import java.time.temporal.TemporalAdjusters

/** State-wide holidays; local exceptions require an explicit profile selection. */
object GermanHolidays {
    val states = listOf("Baden-Württemberg", "Bayern", "Berlin", "Brandenburg", "Bremen", "Hamburg", "Hessen", "Mecklenburg-Vorpommern", "Niedersachsen", "Nordrhein-Westfalen", "Rheinland-Pfalz", "Saarland", "Sachsen", "Sachsen-Anhalt", "Schleswig-Holstein", "Thüringen")
    fun dates(year: Int, state: String, regional: List<String> = emptyList()): Map<LocalDate, String> {
        val a=year%19; val b=year/100; val c=year%100; val d=b/4; val e=b%4; val f=(b+8)/25; val g=(b-f+1)/3
        val h=(19*a+b-d-g+15)%30; val i=c/4; val k=c%4; val l=(32+2*e+2*i-h-k)%7; val m=(a+11*h+22*l)/451
        val easter=LocalDate.of(year,(h+l-7*m+114)/31,(h+l-7*m+114)%31+1)
        val result = linkedMapOf<LocalDate,String>()
        fun fixed(month: Int, day: Int, name: String) { result[LocalDate.of(year,month,day)] = name }
        fixed(1,1,"Neujahr"); result[easter.minusDays(2)]="Karfreitag"; result[easter.plusDays(1)]="Ostermontag"
        fixed(5,1,"Tag der Arbeit"); result[easter.plusDays(39)]="Christi Himmelfahrt"; result[easter.plusDays(50)]="Pfingstmontag"
        fixed(10,3,"Tag der Deutschen Einheit"); fixed(12,25,"1. Weihnachtstag"); fixed(12,26,"2. Weihnachtstag")
        if (state in listOf("Baden-Württemberg","Bayern","Sachsen-Anhalt")) fixed(1,6,"Heilige Drei Könige")
        if ((state=="Berlin" && year>=2019) || (state=="Mecklenburg-Vorpommern" && year>=2023)) fixed(3,8,"Internationaler Frauentag")
        if (state in listOf("Baden-Württemberg","Bayern","Hessen","Nordrhein-Westfalen","Rheinland-Pfalz","Saarland") || "CORPUS" in regional) result[easter.plusDays(60)]="Fronleichnam"
        if (state=="Saarland" || "ASSUMPTION" in regional) fixed(8,15,"Mariä Himmelfahrt")
        if ("AUGSBURG" in regional) fixed(8,8,"Augsburger Friedensfest")
        if (state=="Thüringen" && year>=2019) fixed(9,20,"Weltkindertag")
        if (state in listOf("Brandenburg","Bremen","Hamburg","Mecklenburg-Vorpommern","Niedersachsen","Sachsen","Sachsen-Anhalt","Schleswig-Holstein","Thüringen")) fixed(10,31,"Reformationstag")
        if (state in listOf("Baden-Württemberg","Bayern","Nordrhein-Westfalen","Rheinland-Pfalz","Saarland")) fixed(11,1,"Allerheiligen")
        if (state=="Sachsen") result[LocalDate.of(year,11,23).with(TemporalAdjusters.previous(DayOfWeek.WEDNESDAY))]="Buß- und Bettag"
        if (state=="Brandenburg") { result[easter]="Ostersonntag"; result[easter.plusDays(49)]="Pfingstsonntag" }
        if (state=="Berlin" && year==2025) fixed(5,8,"Tag der Befreiung")
        return result
    }
}
