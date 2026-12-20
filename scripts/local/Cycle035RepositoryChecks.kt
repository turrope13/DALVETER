package cycle035repository
import ru.dikora.app.data.weather.*
import ru.dikora.app.data.backup.LocalRestoreWriteBarrier
import android.net.Uri
import java.io.File

private class MemoryStorage(var snapshot: WeatherSnapshot = WeatherSnapshot()): WeatherStorage {
    var failed = false
    var afterUpdate: () -> Unit = {}
    var updates = 0
    var uncertain = false
    override fun load(): WeatherLoadResult = if(failed) WeatherLoadResult.Failure("read") else WeatherLoadResult.Success(snapshot.locations,snapshot.observations,snapshot.forecasts)
    override fun update(transform:(WeatherSnapshot)->WeatherSnapshot):WeatherWriteResult {
        updates++
        if(failed) return WeatherWriteResult.Failure("read")
        if(uncertain) return WeatherWriteResult.Failure("uncertain", uncertain=true)
        return try { snapshot=transform(snapshot); afterUpdate(); WeatherWriteResult.Updated(snapshot) } catch(e:Exception) { WeatherWriteResult.Failure(e.message ?: "rejected") }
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
    test("weather cache is readmitted at exact receipt time after a clock rollback") {
        val location = WeatherLocation(id = "receipt-clock", name = "Synthetic place")
        val forecast = WeatherForecast(
            location.id, 2_000L, 3_000L, "fixture-source", "fixture-credit",
            daily = listOf(WeatherForecastPoint(2_700L, temperatureC = 7.0))
        )
        val original = WeatherSnapshot(locations = listOf(location), forecasts = listOf(forecast))
        val storage = MemoryStorage(original)
        var clock = 2_500L
        var providerCalls = 0
        val offlineProvider = object : WeatherForecastProvider {
            override suspend fun fetch(location: WeatherLocation): WeatherForecastResult {
                providerCalls++
                return WeatherForecastResult.NotConfigured
            }
        }
        val subject = WeatherRepository(storage, WeatherPhotoStore(), offlineProvider, forecastClock = { clock })
        val cached = WeatherForecastResult.Available(forecast, fromCache = true)
        check(subject.fetchForecast(location) == cached && providerCalls == 0) {
            "The initially fresh fixture must be served from cache"
        }
        clock = forecast.fetchedAt - 1L
        check(subject.fetchForecast(location) == WeatherForecastResult.NotConfigured && providerCalls == 1) {
            "The offline fallback must not serve a future-received cache"
        }
        check(storage.updates == 0 && storage.snapshot == original)
        clock = forecast.fetchedAt
        check(subject.fetchForecast(location) == cached && providerCalls == 1) {
            "The identical fixture must be served from cache at exact receipt time"
        }
        check(storage.updates == 0 && storage.snapshot == original)
    }
    test("saving an unchanged weather observation keeps the revision for a second editor") {
        reset()
        val before = s.snapshot
        check(repo.saveObservation(a.copy(comment = "  ${a.comment}  "), a.updatedAt) is WeatherWriteResult.Updated)
        check(s.snapshot == before && photos.deleted.isEmpty())
        check(repo.saveObservation(a.copy(comment = "new"), a.updatedAt) is WeatherWriteResult.Updated)
        check(s.snapshot.observations.single().updatedAt > a.updatedAt)
        check(repo.saveObservation(a, a.updatedAt) is WeatherWriteResult.Failure)
        check(s.snapshot.observations.single().comment == "new")
    }
    test("an unchanged linked observation still restores its missing weather location") {
        reset()
        val linked = a.copy(mapPlaceId = "missing-map-place")
        s.snapshot = s.snapshot.copy(observations = listOf(linked))
        check(repo.saveObservation(linked, linked.updatedAt) is WeatherWriteResult.Updated)
        check(s.snapshot.locations.any { it.mapPlaceId == "missing-map-place" })
    }
    test("restore admission denies weather photo operations before storage access") {
        reset(); val before=s.snapshot; val n=s.updates
        requireNotNull(LocalRestoreWriteBarrier.instance.tryExclusive()).use {
            check(repo.saveObservation(a.copy(photoFileName="new.jpg"),a.updatedAt) is WeatherWriteResult.Failure)
            check(repo.deleteObservation(a.id,a) is WeatherWriteResult.Failure)
            check(!repo.discardPhoto("unused.jpg"))
            check(s.snapshot==before && s.updates==n && photos.deleted.isEmpty())
        }
    }
    test("weather admission survives metadata update and photo cleanup") {
        reset()
        val barrier=LocalRestoreWriteBarrier.instance
        s.afterUpdate={check(barrier.state().writers>0 && barrier.tryExclusive()==null)}
        photos.beforeDelete={check(barrier.state().writers>0 && barrier.tryExclusive()==null)}
        try {
            check(repo.saveObservation(a.copy(photoFileName="new.jpg"),a.updatedAt) is WeatherWriteResult.Updated)
            check(photos.deleted==listOf("one.jpg"))
        } finally { s.afterUpdate={}; photos.beforeDelete={} }
        requireNotNull(barrier.tryExclusive()).close()
    }
    test("uncertain weather metadata never deletes old photo") {
        reset(); s.uncertain=true
        try {
            check(repo.deleteObservation(a.id,a) is WeatherWriteResult.Failure)
            check(photos.deleted.isEmpty() && s.snapshot.observations==listOf(a))
        } finally { s.uncertain=false }
        requireNotNull(LocalRestoreWriteBarrier.instance.tryExclusive()).close()
    }
    test("weather cleanup cancellation releases outer and nested leases") {
        reset()
        val cancelled=java.util.concurrent.CancellationException("fixture")
        photos.beforeDelete={throw cancelled}
        try { check(runCatching { repo.deleteObservation(a.id,a) }.exceptionOrNull()===cancelled) }
        finally { photos.beforeDelete={} }
        check(photos.deleted.isEmpty())
        requireNotNull(LocalRestoreWriteBarrier.instance.tryExclusive()).close()
    }
    println("WeatherRepository: $passed scenarios")
}
