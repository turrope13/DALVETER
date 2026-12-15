package dalveter.intelligence
fun telemetryChecks(): Int {
    var count=0
    fun v(name:String,ok:Boolean) { check(ok){"telemetry $name"}; count++; println("PASS telemetry $name") }
    fun bad(name:String,f:()->Unit)=v(name,runCatching(f).isFailure)
    val a=TrackedDevice("a",DeviceKind.COLLAR); val b=TrackedDevice("b",DeviceKind.NAVIGATOR)
    val list=mutableListOf(b,a); val roster=DeviceRoster(list); list.clear()
    v("roster copied",roster.devices.size==2)
    bad("duplicate roster"){DeviceRoster(listOf(a,a))}
    bad("bad ID"){TrackedDevice("a b",DeviceKind.OTHER)}
    bad("oversize roster"){DeviceRoster((1..257).map{TrackedDevice("a$it",DeviceKind.OTHER)})}
    bad("empty reading"){DeviceTelemetry("a")}
    bad("bad charge"){DeviceTelemetry("a",battery=Observation(101,"x",1))}
    bad("bad accuracy policy"){TrackingPolicy(maxAccuracyMeters=Double.NaN)}
    bad("bad age policy"){TrackingPolicy(positionMaxAge=-1)}
    fun p(t:Long?=100,lon:Double=0.0,acc:Double?=5.0,source:String="x",id:String="a")=DeviceTelemetry(id,position=Observation(GeoFix(GeoPoint(0.0,lon),acc),source,t))
    fun q(t:Long?=100,value:Int=50,source:String="x",id:String="a")=DeviceTelemetry(id,battery=Observation(value,source,t))
    val policy=TrackingPolicy(positionMaxAge=10,batteryMaxAge=20,maxAccuracyMeters=25.0)
    fun review(vararg r:DeviceTelemetry)=TrackingAdvisor.review(roster,r.toList(),100,policy)
    fun s(vararg r:DeviceTelemetry)=review(*r).devices.first()
    v("missing both",review().devices.all{it.position.state==MetricState.MISSING && it.battery.state==MetricState.MISSING})
    v("stable order",review().devices.map{it.device.id}==listOf("a","b"))
    v("unknown ignored",review(p(id="c")).ignoredUnknownCount==1)
    v("fresh position",s(p()).position.state==MetricState.FRESH)
    v("fresh charge",s(q()).battery.observation?.value==50)
    v("separate fields",s(p(),q()).position.state==MetricState.FRESH && s(p(),q()).battery.state==MetricState.FRESH)
    v("position missing",s(q()).position.state==MetricState.MISSING)
    v("charge missing",s(p()).battery.state==MetricState.MISSING)
    v("position stale",s(p(89)).position.state==MetricState.STALE)
    v("position boundary",s(p(90)).position.state==MetricState.FRESH)
    v("charge stale",s(q(79)).battery.state==MetricState.STALE)
    v("charge boundary",s(q(80)).battery.state==MetricState.FRESH)
    v("unknown time",s(p(null)).position.state==MetricState.UNKNOWN_TIME)
    v("future time",s(p(101)).position.state==MetricState.FUTURE)
    v("future not replace",s(p(101),p(99)).position.observation?.observedEpochSeconds==99L)
    v("latest selected",s(p(99),p(100)).position.observation?.observedEpochSeconds==100L)
    v("position conflict",s(p(),p(lon=0.01)).position.state==MetricState.CONFLICT)
    v("position hidden",s(p(),p(lon=0.01)).position.observation==null)
    v("charge conflict",s(q(),q(value=51)).battery.state==MetricState.CONFLICT)
    v("charge hidden",s(q(),q(value=51)).battery.observation==null)
    v("duplicate accepted",s(p(),p()).position.state==MetricState.FRESH)
    v("source ordering",s(p(source="z"),p(source="a")).position.observation?.source=="a")
    v("accuracy missing",s(p(acc=null)).position.state==MetricState.UNKNOWN_ACCURACY)
    v("accuracy low",s(p(acc=26.0)).position.state==MetricState.LOW_ACCURACY)
    v("accuracy boundary",s(p(acc=25.0)).position.state==MetricState.FRESH)
    v("poor latest not replaced",s(p(99),p(100,acc=30.0)).position.state==MetricState.LOW_ACCURACY)
    v("stale hidden",s(p(80)).position.observation==null)
    v("low charge notice",review(q(value=20)).notices.any{it.key=="tracking:a:battery" && it.priority==ReviewPriority.VERIFY})
    v("normal charge info",review(q(value=21)).notices.any{it.key=="tracking:a:battery" && it.priority==ReviewPriority.INFORMATION})
    bad("invalid now"){TrackingAdvisor.review(roster,emptyList(),-1)}
    bad("oversize readings"){TrackingAdvisor.review(roster,List(2001){p()},100)}
    val batch=TelemetryCollector.collect(listOf(TelemetryFeed("c"){listOf(p())},TelemetryFeed("a"){error("private coordinates")},TelemetryFeed("b"){emptyList()}))
    v("feed states",batch.feeds.map{it.state}==listOf(FeedState.FAILED,FeedState.EMPTY,FeedState.RECEIVED))
    v("feed independent",batch.readings==listOf(p()))
    v("exception privacy",!batch.feeds.toString().contains("private coordinates"))
    v("empty collector",TelemetryCollector.collect(emptyList()).feeds.isEmpty())
    v("oversize feed",TelemetryCollector.collect(listOf(TelemetryFeed("a"){List(2001){p()}})).feeds.single().state==FeedState.LIMIT_EXCEEDED)
    v("combined cap",TelemetryCollector.collect(listOf(TelemetryFeed("a"){List(1500){p()}},TelemetryFeed("b"){List(501){p()}})).readings.size==1500)
    bad("duplicate feed"){TelemetryCollector.collect(List(2){TelemetryFeed("a"){emptyList()}})}
    bad("bad feed ID"){TelemetryFeed("!"){emptyList()}}
    v("cancel propagated",runCatching{TelemetryCollector.collect(listOf(TelemetryFeed("a"){throw java.util.concurrent.CancellationException()}))}.exceptionOrNull() is java.util.concurrent.CancellationException)
    fun move(x:DeviceTelemetry,y:DeviceTelemetry)=MotionAdvisor.compare(x,y,100,60,policy)
    v("different device",move(p(90),p(id="b")).state==MotionState.DIFFERENT_DEVICE)
    v("missing fix",move(q(90),p()).state==MotionState.INSUFFICIENT)
    v("different source",move(p(90),p(source="y")).state==MotionState.DIFFERENT_SOURCE)
    v("unknown motion time",move(p(null),p()).state==MotionState.INVALID_TIME)
    v("reverse time",move(p(100),p(99)).state==MotionState.INVALID_TIME)
    v("equal time",move(p(),p()).state==MotionState.INVALID_TIME)
    v("future motion",move(p(99),p(101)).state==MotionState.INVALID_TIME)
    v("motion interval",move(p(39),p()).state==MotionState.INVALID_TIME)
    v("stale motion",move(p(70),p(89)).state==MotionState.STALE)
    v("motion low accuracy",move(p(90,acc=26.0),p()).state==MotionState.LOW_ACCURACY)
    v("motion unknown accuracy",move(p(90,acc=null),p()).state==MotionState.LOW_ACCURACY)
    v("uncertain motion",move(p(90),p()).state==MotionState.UNCERTAIN)
    v("uncertain no number",move(p(90),p()).straightLineMeters==null)
    val moved=move(p(90),p(lon=0.001))
    v("displacement",moved.state==MotionState.DISPLACEMENT && moved.straightLineMeters!! in 111.0..112.0)
    v("average",moved.averageDisplacementMps!! in 11.1..11.2)
    val x=s(p()).position; val y=s(p(lon=0.001)).position
    v("range",RelativeRange.meters(x,y,100)!! in 111.0..112.0)
    v("range missing",RelativeRange.meters(x,Metric(MetricState.MISSING,null),100)==null)
    v("range stale",RelativeRange.meters(x,y,221)==null)
    v("range future",RelativeRange.meters(x,y,99)==null)
    v("range skew",RelativeRange.meters(x,s(p(90)).position,100,maxSkew=9)==null)
    v("range skew boundary",RelativeRange.meters(x,s(p(90)).position,100,maxSkew=10)!=null)
    v("range accuracy",RelativeRange.meters(x,y,100,maxAccuracy=4.0)==null)
    val unified=ConnectedContextAdvisor.review(ContextSnapshot(),roster,batch,100,trackingPolicy=policy)
    v("unified original",unified.notices.any{it.key=="geo:route"})
    v("unified tracking",unified.notices.any{it.key=="tracking:a:position"})
    v("unified failure",unified.notices.any{it.key=="feed:a" && it.priority==ReviewPriority.VERIFY})
    v("unique keys",unified.notices.map{it.key}.distinct().size==unified.notices.size)
    v("stable notices",unified.notices==unified.notices.sortedWith(compareBy<ReviewNotice>{it.priority.ordinal}.thenBy{it.key}))
    bad("duplicate reports"){ConnectedContextAdvisor.review(ContextSnapshot(),roster,batch.copy(feeds=listOf(batch.feeds.first(),batch.feeds.first())),100)}
    return count
}
