package cycle035repository
import ru.dikora.app.data.weather.*
import android.net.Uri
import java.io.File

private class MemoryStorage(var snapshot: WeatherSnapshot = WeatherSnapshot()): WeatherStorage {
    var failed = false
    override fun load(): WeatherLoadResult = if(failed) WeatherLoadResult.Failure("read") else WeatherLoadResult.Success(snapshot.locations,snapshot.observations,snapshot.forecasts)
    override fun update(transform:(WeatherSnapshot)->WeatherSnapshot):WeatherWriteResult {
        if(failed) return WeatherWriteResult.Failure("read")
        return try { snapshot=transform(snapshot); WeatherWriteResult.Updated(snapshot) } catch(e:Exception) { WeatherWriteResult.Failure(e.message ?: "rejected") }
    }
}
suspend fun main() {
    var passed=0
    suspend fun test(name:String,body:suspend ()->Unit){body();passed++;println("PASS $name")}
    val s=MemoryStorage(); val photos=WeatherPhotoStore(); var calls=0
    val provider=object:WeatherForecastProvider{ override suspend fun fetch(location:WeatherLocation):WeatherForecastResult { calls++; return WeatherForecastResult.NotConfigured } }
    val repo=WeatherRepository(s,photos,provider)
    val a=WeatherObservation(id="a",comment="первый",photoFileName="one.jpg")
    val l=WeatherLocation(id="l",name="Озеро",mapPlaceId="m",latitude=60.0,longitude=30.0)
    fun reset(){s.snapshot=WeatherSnapshot(listOf(l),listOf(a));s.failed=false;calls=0;photos.deleted.clear()}
    test("stale observation deletion keeps data and photo"){reset();check(repo.deleteObservation(a.id,a.copy(comment="old")) is WeatherWriteResult.Failure);check(s.snapshot.observations==listOf(a)&&photos.deleted.isEmpty())}
    test("confirmed deletion removes unreferenced photo"){reset();check(repo.deleteObservation(a.id,a) is WeatherWriteResult.Updated);check(s.snapshot.observations.isEmpty()&&photos.deleted==listOf("one.jpg"))}
    test("shared photo remains"){reset();s.snapshot=s.snapshot.copy(observations=listOf(a,a.copy(id="b")));check(repo.deleteObservation(a.id,a) is WeatherWriteResult.Updated);check(photos.deleted.isEmpty())}
    test("stale favorite fails"){reset();check(repo.setObservationFavorite(a.id,true,a.copy(comment="old")) is WeatherWriteResult.Failure);check(s.snapshot.observations==listOf(a))}
    test("favorite confirmed"){reset();check(repo.setObservationFavorite(a.id,true,a) is WeatherWriteResult.Updated);check(s.snapshot.observations.single().isFavorite)}
    test("stale location cannot be forgotten"){reset();check(repo.forgetLocation(l.id,l.copy(latitude=61.0)) is WeatherWriteResult.Failure);check(s.snapshot.locations==listOf(l))}
    test("linked observation protects location"){reset();s.snapshot=s.snapshot.copy(observations=listOf(a.copy(mapPlaceId="m")));check(repo.forgetLocation(l.id,l) is WeatherWriteResult.Failure)}
    test("stale location favorite fails"){reset();check(repo.setLocationFavorite(l.id,true,l.copy(isFavorite=true)) is WeatherWriteResult.Failure)}
    test("ambiguous MAP relationship blocks write"){reset();s.snapshot=s.snapshot.copy(locations=listOf(l,l.copy(id="other")));check(repo.saveMapPlace("Озеро","m",60.0,30.0) is WeatherWriteResult.Failure);check(s.snapshot.locations.size==2)}
    test("ambiguous named place blocks write"){reset();val n=l.copy(mapPlaceId=null,latitude=null,longitude=null);s.snapshot=s.snapshot.copy(locations=listOf(n,n.copy(id="other")));check(repo.saveNamedPlace(n.name) is WeatherWriteResult.Failure)}
    test("ambiguous GPS place blocks write"){reset();val n=l.copy(mapPlaceId=null);s.snapshot=s.snapshot.copy(locations=listOf(n,n.copy(id="other")));check(repo.saveGpsPlace(60.0,30.0) is WeatherWriteResult.Failure)}
    test("read failure prevents dispatch"){reset();s.failed=true;check(repo.fetchForecast(l) is WeatherForecastResult.Failure);check(calls==0)}
    test("missing location prevents dispatch"){reset();check(repo.fetchForecast(l.copy(id="absent")) is WeatherForecastResult.Failure);check(calls==0)}
    test("changed coordinates prevent dispatch"){reset();check(repo.fetchForecast(l.copy(latitude=61.0)) is WeatherForecastResult.Failure);check(calls==0)}
    test("valid location permits provider"){reset();check(repo.fetchForecast(l)==WeatherForecastResult.NotConfigured);check(calls==1)}
    test("orphan cache not returned"){reset();val n=System.currentTimeMillis();s.snapshot=s.snapshot.copy(locations=emptyList(),forecasts=listOf(WeatherForecast(l.id,n-1000,n+10000,"test","test",WeatherForecastPoint(n-1000,temperatureC=1.0))));check(repo.cachedForecast(l.id)==null)}
    val now=System.currentTimeMillis()
    val met=WeatherForecast(l.id,now-30000,now+600000,MetForecastAdapter.SOURCE,"credit",
        hourly=listOf(WeatherForecastPoint(now+300000,temperatureC=12.0)),metCache=MetCacheMetadata("60","30",null))
    fun cache(vararg rows:WeatherForecast) { reset();s.snapshot=s.snapshot.copy(forecasts=rows.toList()) }
    test("056 matching MET location reuses forecast"){cache(met);check(repo.fetchForecast(l) is WeatherForecastResult.Available && calls==0)}
    test("056 changed MET coordinates block stale fallback"){cache(met.copy(metCache=MetCacheMetadata("59","30",null)));check(repo.fetchForecast(l)==WeatherForecastResult.NotConfigured && calls==1 && repo.cachedForecast(l.id)==null)}
    test("056 duplicate cache blocks dispatch"){cache(met,met);check(repo.fetchForecast(l) is WeatherForecastResult.Failure && calls==0 && s.snapshot.forecasts.size==2)}
    test("056 missing MET binding blocked"){cache(met.copy(metCache=null));check(repo.cachedForecast(l.id)==null)}
    test("056 provider name without binding rejected on save"){reset();check(repo.saveForecast(met.copy(metCache=null)) is WeatherWriteResult.Failure)}
    test("056 empty location name blocks dispatch"){reset();val blank=l.copy(name=" ");s.snapshot=s.snapshot.copy(locations=listOf(blank));check(repo.fetchForecast(blank) is WeatherForecastResult.Failure && calls==0)}
    println("WeatherRepository: $passed scenarios")
}
