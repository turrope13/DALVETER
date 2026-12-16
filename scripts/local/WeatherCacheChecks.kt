import ru.dikora.app.data.weather.*

fun main() {
    var passed = 0
    fun test(name: String, block: () -> Unit) { block(); passed++; println("PASS $name") }
    val now = 1000L
    val loc = WeatherLocation(id="a", name="Озеро")
    val obs = WeatherObservation(id="o", observedAt=800, temperatureC=2.0)
    val forecast = WeatherForecast("a", 900, 1100, "source", "credit", WeatherForecastPoint(950, temperatureC=5.0))
    fun preview(f: WeatherForecast, rows: List<WeatherObservation> = listOf(obs)) = selectHomeWeatherPreview(WeatherLoadResult.Success(listOf(loc),rows,listOf(f)), now)
    test("future current sample does not replace observation") { check(preview(forecast.copy(current=forecast.current!!.copy(time=1001))).observation == obs) }
    test("missing current temperature falls back to observation") { check(preview(forecast.copy(current=forecast.current!!.copy(temperatureC=null))).observation == obs) }
    test("nonfinite current temperature is not displayed") { check(preview(forecast.copy(current=forecast.current!!.copy(temperatureC=Double.NaN))).observation == obs) }
    test("zero is genuine temperature") { check(preview(forecast.copy(current=forecast.current!!.copy(temperatureC=0.0))).forecast != null) }
    test("valid forecast wins") { check(preview(forecast).forecast == forecast) }
    test("out-of-range observation not selected") { check(preview(forecast.copy(validUntil=now),listOf(obs.copy(temperatureC=100.0))).observation == null) }
    test("newer empty observation does not hide measured temperature") { check(preview(forecast.copy(validUntil=now), listOf(obs,obs.copy(id="x",observedAt=900,temperatureC=null))).observation == obs) }
    test("reject future fetch") { check(forecastReplacementProblem(null, forecast.copy(fetchedAt=1001), now) != null) }
    test("reject invalid fetch timestamp") { check(forecastReplacementProblem(null, forecast.copy(fetchedAt=0), now) != null) }
    test("reject older response") { check(forecastReplacementProblem(forecast, forecast.copy(fetchedAt=899), now) != null) }
    test("reject conflicting same-version response") { check(forecastReplacementProblem(forecast, forecast.copy(sourceName="other"), now) != null) }
    test("allow identical cache retry") { check(forecastReplacementProblem(forecast, forecast, now) == null) }
    test("reject stale response replacing current cache") { check(forecastReplacementProblem(forecast, forecast.copy(fetchedAt=950,validUntil=now), now) != null) }
    test("allow newer current forecast") { check(forecastReplacementProblem(forecast, forecast.copy(fetchedAt=950), now) == null) }
    test("allow first stale forecast for offline reading") { check(forecastReplacementProblem(null, forecast.copy(validUntil=now), now) == null) }
    test("allow recovery from future cached timestamp") { check(forecastReplacementProblem(forecast.copy(fetchedAt=2000), forecast, now) == null) }
    test("reject wrong cache identity") { check(forecastReplacementProblem(forecast, forecast.copy(locationId="b",fetchedAt=950), now) != null) }
    test("do not return future cache") { check(!forecastCacheUsable(forecast.copy(fetchedAt=now+1), now)) }
    test("stale cache remains available with its timestamp") { check(forecastCacheUsable(forecast.copy(validUntil=now), now)) }
    test("fresh cache avoids request") { check(forecastMayServeWithoutRequest(forecast, now)) }
    test("missing cache requests provider") { check(!forecastMayServeWithoutRequest(null, now)) }
    test("expiry boundary requests provider") { check(!forecastMayServeWithoutRequest(forecast.copy(validUntil=now), now)) }
    test("future fetched timestamp cannot suppress request") { check(!forecastMayServeWithoutRequest(forecast.copy(fetchedAt=now+1), now)) }
    test("missing expiry cannot suppress request") { check(!forecastMayServeWithoutRequest(forecast.copy(validUntil=null), now)) }
    test("blank source cannot suppress request") { check(!forecastMayServeWithoutRequest(forecast.copy(sourceName=" "), now)) }
    test("empty forecast cannot suppress requests") { check(!forecastMayServeWithoutRequest(forecast.copy(current=null),now)) }
    test("timestamp-only forecast cannot suppress requests") { check(!forecastCacheUsable(forecast.copy(current=WeatherForecastPoint(950)),now)) }
    test("duplicate hourly timestamps rejected") { val p=forecast.current!!; check(!forecastCacheUsable(forecast.copy(hourly=listOf(p,p)),now)) }
    test("unsorted daily timestamps rejected") { val p=forecast.current!!; check(!forecastCacheUsable(forecast.copy(daily=listOf(p,p.copy(time=900))),now)) }
    test("zero wind and precipitation are real data") { check(forecastCacheUsable(forecast.copy(current=WeatherForecastPoint(950,windSpeedMps=0.0,precipitationMm=0.0)),now)) }
    test("invalid pressure rejects payload") { check(forecastReplacementProblem(null,forecast.copy(current=forecast.current!!.copy(pressureHpa=0.0)),now)!=null) }
    test("invalid humidity rejects payload") { check(!forecastCacheUsable(forecast.copy(current=forecast.current!!.copy(humidityPercent=101)),now)) }
    test("valid hourly-only forecast can be cached") { check(forecastMayServeWithoutRequest(forecast.copy(current=null,hourly=listOf(forecast.current!!)),now)) }
    test("invalid legacy payload recovers from older valid response") { check(forecastReplacementProblem(forecast.copy(fetchedAt=950,current=null),forecast,now)==null) }
    test("home does not display corrupted forecast") { check(preview(forecast.copy(current=forecast.current!!.copy(windSpeedMps=Double.NaN))).observation==obs) }
    test("bounded number of points") { check(!forecastCacheUsable(forecast.copy(hourly=(1L..500L).map { WeatherForecastPoint(it,temperatureC=1.0) }),now)) }
    val upcoming = forecast.copy(current=null, hourly=listOf(WeatherForecastPoint(now+100,temperatureC=3.0)))
    test("hourly forecast displayed separately from observation") { val p=preview(upcoming); check(p.forecast==upcoming && p.isUpcoming && p.forecastPoint?.time==now+100 && p.observation==null) }
    test("past hourly sample not displayed as current") { check(preview(upcoming.copy(hourly=listOf(WeatherForecastPoint(now-1,temperatureC=3.0)))).observation==obs) }
    test("far future forecast not displayed") { check(preview(upcoming.copy(hourly=listOf(WeatherForecastPoint(now+7200001,temperatureC=3.0)))).observation==obs) }
    test("hourly forecast expiry enforced") { check(preview(upcoming.copy(validUntil=now)).observation==obs) }
    test("nearest valid temperature chosen") { check(preview(upcoming.copy(hourly=listOf(WeatherForecastPoint(now,windSpeedMps=1.0),WeatherForecastPoint(now+100,temperatureC=3.0),WeatherForecastPoint(now+200,temperatureC=4.0)))).forecastPoint?.temperatureC==3.0) }
    test("exact current time hourly forecast explicitly marked") { check(preview(upcoming.copy(hourly=listOf(WeatherForecastPoint(now,temperatureC=0.0)))).isUpcoming) }
    test("conflicting cached forecast suppressed") { check(selectHomeWeatherPreview(WeatherLoadResult.Success(listOf(loc),listOf(obs),listOf(upcoming,upcoming.copy(sourceName="other"))),now).observation==obs) }
    test("missing place suppresses hourly forecast") { check(selectHomeWeatherPreview(WeatherLoadResult.Success(emptyList(),listOf(obs),listOf(upcoming)),now).observation==obs) }
    test("explicit current forecast preferred over upcoming") { check(!preview(forecast.copy(hourly=upcoming.hourly)).isUpcoming) }
    val otherLoc = loc.copy(id="b", name="Лес")
    fun compare(a: WeatherForecast,b: WeatherForecast) = selectHomeWeatherPreview(WeatherLoadResult.Success(listOf(loc,otherLoc),emptyList(),listOf(a,b)),now)
    test("fresh sample wins over newer download") {
        val newerDownload = forecast.copy(locationId="b",fetchedAt=999,current=forecast.current!!.copy(time=940))
        check(compare(forecast,newerDownload).forecast==forecast)
    }
    test("earlier upcoming sample still wins") {
        val later = upcoming.copy(locationId="b",fetchedAt=999,hourly=listOf(WeatherForecastPoint(now+101,temperatureC=9.0)))
        check(compare(upcoming,later).forecast==upcoming)
    }
    test("equal current sample uses newer download") { check(compare(forecast,forecast.copy(locationId="b",fetchedAt=999)).forecast?.locationId=="b") }
    test("empty forecast page has zero page number") { check(forecastPage(listOf(WeatherForecastPoint(now)),Int.MAX_VALUE)==ForecastPage(emptyList(),0,0,0)) }
    test("sparse forecast pages preserve order") { val rows=(1L..60L).map { if(it%2==0L) WeatherForecastPoint(it,temperatureC=0.0) else WeatherForecastPoint(it) }; val page=forecastPage(rows,1); check(page.number==2 && page.pages==3 && page.total==30 && page.points.map{it.time}==(26L..48L step 2).toList()) }
    test("out-of-range page selects final partial page") { val rows=(1L..25L).map{WeatherForecastPoint(it,windSpeedMps=0.0)}; check(forecastPage(rows,Int.MAX_VALUE)==ForecastPage(rows.takeLast(1),3,3,25)) }
    test("every individual metric constitutes weather data") { val p=WeatherForecastPoint(now); check(listOf(p.copy(temperatureC=0.0),p.copy(feelsLikeC=0.0),p.copy(precipitationProbabilityPercent=0),p.copy(precipitationMm=0.0),p.copy(windSpeedMps=0.0),p.copy(windDirectionDegrees=0),p.copy(windGustMps=0.0),p.copy(humidityPercent=0),p.copy(pressureHpa=1000.0),p.copy(cloudCoverPercent=0),p.copy(visibilityKm=0.0),p.copy(sunriseAt=1),p.copy(sunsetAt=1)).all(::forecastPointHasData));check(!forecastPointHasData(p)) }
    test("exactly 500 combined points accepted") { val rows=(1L..499L).map { WeatherForecastPoint(it,temperatureC=0.0) }; check(forecastPayloadUsable(forecast.copy(hourly=rows))) }
    test("501 combined points across series rejected") { val hourly=(1L..250L).map { WeatherForecastPoint(it,temperatureC=0.0) }; check(!forecastPayloadUsable(forecast.copy(hourly=hourly,daily=hourly))) }
    test("one real metric among timestamp-only rows accepted") { check(forecastPayloadUsable(forecast.copy(current=null,hourly=listOf(WeatherForecastPoint(1),WeatherForecastPoint(2,humidityPercent=0)),daily=listOf(WeatherForecastPoint(1))))) }
    test("invalid final daily point rejects otherwise usable forecast") { check(!forecastPayloadUsable(forecast.copy(daily=listOf(WeatherForecastPoint(1),WeatherForecastPoint(2,cloudCoverPercent=-1))))) }
    test("each forecast series has independent timestamp order") { check(forecastPayloadUsable(forecast.copy(hourly=listOf(WeatherForecastPoint(2)),daily=listOf(WeatherForecastPoint(1))))) }
    val good = WeatherLoadResult.Success(listOf(loc), listOf(obs), listOf(forecast))
    test("valid snapshot and expired forecast are not corruption") {
        check(!homeWeatherHasIssues(good, now))
        check(!homeWeatherHasIssues(good, 1100))
    }
    test("orphan forecast degrades Home health even when observation is usable") {
        val data = good.copy(forecasts = listOf(forecast.copy(locationId="absent")))
        check(selectHomeWeatherPreview(data, now).observation == obs)
        check(homeWeatherHasIssues(data, now))
    }
    test("duplicate identical cache rows are ambiguous") {
        check(homeWeatherHasIssues(good.copy(forecasts=listOf(forecast, forecast)), now))
        check(homeWeatherHasIssues(good.copy(locations=listOf(loc,loc)), now))
    }
    test("clock rollback invalidates previously healthy forecast") {
        check(!homeWeatherHasIssues(good, now))
        check(homeWeatherHasIssues(good, 899))
    }
    test("invalid and future observations reported; missing temperature is legitimate") {
        check(homeWeatherHasIssues(good.copy(observations=listOf(obs.copy(temperatureC=Double.NaN))), now))
        check(homeWeatherHasIssues(good.copy(observations=listOf(obs.copy(observedAt=now+1))), now))
        check(homeWeatherHasIssues(good.copy(observations=listOf(obs,obs)), now))
        check(!homeWeatherHasIssues(good.copy(observations=listOf(obs.copy(temperatureC=null))), now))
    }
    test("expiry before fetch rejects inconsistent cache") {
        val invalid = forecast.copy(validUntil=forecast.fetchedAt-1)
        check(!forecastCacheUsable(invalid,now))
        check(forecastReplacementProblem(null,invalid,now)!=null)
    }
    test("equal expiry remains readable as stale") {
        val expired = forecast.copy(validUntil=forecast.fetchedAt)
        check(forecastCacheUsable(expired,now))
        check(!forecastMayServeWithoutRequest(expired,now))
    }
    println("Weather cache: $passed scenarios")
}
