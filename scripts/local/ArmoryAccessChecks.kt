package ru.dikora.app.data.armory

import java.time.LocalDate
import java.util.UUID

fun main() {
    var count=0
    fun test(name:String, block:()->Unit){block();count++;println("PASS $name")}
    test("closed by default and no unsolicited result") { val s=ArmoryCredentialSession();s.complete(true,1);s.resume();check(s.remaining(1)==0L) }
    test("single pending challenge") { val s=ArmoryCredentialSession();check(!s.begin(0));s.resume();check(s.begin(1)&&s.pending&&!s.begin(2));s.complete(false,3);check(!s.pending&&s.remaining(3)==0L) }
    test("successful result before resume") { val s=ArmoryCredentialSession();s.resume();check(s.begin(1));s.pause();s.complete(true,10);check(s.remaining(10)==0L);s.resume();check(s.remaining(11)==299999L) }
    test("successful result after resume and replay denied") { val s=ArmoryCredentialSession();s.resume();s.begin(1);s.pause();s.resume();s.complete(true,5);check(s.remaining(5)==300000L);s.pause();s.resume();s.complete(true,6);check(s.remaining(6)==0L) }
    test("challenge timeout and reversed time") { for(t in listOf(0L,120001L,Long.MAX_VALUE)){val s=ArmoryCredentialSession();s.resume();s.begin(1);s.complete(true,t);check(s.remaining(t)==0L)} }
    test("absolute session timeout and manual lock") { val s=ArmoryCredentialSession();s.resume();s.begin(1);s.complete(true,2);check(s.remaining(300001)==1L&&s.remaining(300002)==0L&&s.remaining(1)==0L);s.begin(300003);s.complete(true,300004);s.lock();check(s.remaining(300004)==0L) }
    test("repeated lifecycle and no grant persistence") { val s=ArmoryCredentialSession();repeat(10000){i->val t=i*10L;s.resume();s.begin(t);s.pause();s.complete(true,t+1);s.resume();check(s.remaining(t+2)>0);s.pause();s.resume();check(s.remaining(t+3)==0L)};check(ArmoryCredentialSession().remaining(100)==0L) }
    val today=LocalDate.of(2026,12,14)
    fun doc(days:Long?, review:LocalDate?=today)=ArmoryDocument(UUID.randomUUID(),ArmoryDocumentKind.OTHER,days?.let(today::plusDays),review)
    val list=listOf(doc(-1),doc(0),doc(7),doc(8),doc(30),doc(90),doc(91),doc(null),doc(120,null))
    test("deadline horizons") { for((h,n) in listOf(7 to 2,30 to 4,90 to 5)){val o=armoryOverview(list,today,h);check(o.total==9&&o.passed==1&&o.near==n&&o.unknown==1&&o.unreviewed==1)} }
    test("filters and ordering") { check(filterArmoryDocuments(list,today,7,ArmoryFilter.NEAR).size==2);check(filterArmoryDocuments(list,today,7,ArmoryFilter.ATTENTION).size==5);check(filterArmoryDocuments(list.reversed(),today,7,ArmoryFilter.ALL).last().endDate==null);check(filterArmoryDocuments(list,today,7,ArmoryFilter.UNREVIEWED).size==1) }
    test("unknown future review and leap day") { val f=doc(null,today.plusDays(1));check(armoryOverview(listOf(f),today,30).unreviewed==1);val leap=LocalDate.of(2024,2,29);check(armoryOverview(listOf(doc(null).copy(endDate=leap)),leap.minusDays(7),7).near==1) }
    test("empty and invalid horizon") { check(armoryOverview(emptyList(),today,7).total==0);check(runCatching{armoryOverview(list,today,8)}.isFailure) }
    println("Armory access and overview: $count scenarios passed")
}
