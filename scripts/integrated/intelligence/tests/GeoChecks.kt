package dalveter.intelligence

fun geoChecks(): Int {
    var n=0
    fun v(name:String,ok:Boolean){check(ok){name};n++;println("PASS geo: $name")}
    fun bad(name:String,f:()->Unit)=v(name,runCatching(f).isFailure)
    fun near(a:Double,b:Double,tol:Double=0.1)=kotlin.math.abs(a-b)<tol
    fun p(lat:Double,lon:Double)=GeoPoint(lat,lon)
    val a=p(0.0,0.0); val b=p(0.0,1.0); val mid=p(0.0,0.5)
    val km=111195.08
    v("same point",near(GeoMath.distanceMeters(a,a),0.0)); v("equator degree",near(GeoMath.distanceMeters(a,b),km)); v("symmetry",near(GeoMath.distanceMeters(a,b),GeoMath.distanceMeters(b,a))); v("date line distance",near(GeoMath.distanceMeters(p(0.0,179.5),p(0.0,-179.5)),km)); v("poles equivalent longitude",near(GeoMath.distanceMeters(p(90.0,0.0),p(90.0,140.0)),0.0))
    bad("latitude bounds"){p(91.0,0.0)};bad("longitude bounds"){p(0.0,-181.0)};bad("NaN coordinate"){p(Double.NaN,0.0)};bad("infinite coordinate"){p(0.0,Double.POSITIVE_INFINITY)}
    val route=GeoRoute("r",1,listOf(a,b))
    v("length",near(route.lengthMeters,km));v("midpoint",near(route.project(mid).alongMeters,km/2));v("on line",near(route.project(mid).distanceMeters,0.0));v("perpendicular distance",near(route.project(p(0.01,0.5)).distanceMeters,km/100));v("past end clamps",near(route.project(p(0.0,2.0)).alongMeters,km));v("before start clamps",near(route.project(p(0.0,-1.0)).alongMeters,0.0));v("endpoint distance",near(route.project(p(0.0,2.0)).distanceMeters,km))
    val date=GeoRoute("date",1,listOf(p(0.0,179.5),p(0.0,-179.5)));v("date line projection",near(date.project(p(0.0,180.0)).alongMeters,km/2));v("date line on route",near(date.project(p(0.0,-180.0)).distanceMeters,0.0))
    val pole=GeoRoute("pole",1,listOf(p(89.0,0.0),p(89.0,180.0)));v("polar projection",near(pole.project(p(90.0,90.0)).distanceMeters,0.0));v("polar halfway",near(pole.project(p(90.0,90.0)).alongMeters,pole.lengthMeters/2))
    val corner=GeoRoute("corner",0,listOf(a,b,p(1.0,1.0)));v("second leg",corner.project(p(0.5,1.0)).segmentIndex==1);v("shared endpoint not ambiguous",!corner.project(b,10.0).ambiguous)
    val loop=GeoRoute("loop",0,listOf(a,b,a));v("overlap ambiguous",loop.project(mid,1.0).ambiguous);v("overlap distance",near(loop.project(mid).distanceMeters,0.0))
    val mutable=mutableListOf(a,b);val frozen=GeoRoute("f",0,mutable);mutable.clear();v("snapshot immutable",frozen.points.size==2);bad("mutable cast protected"){(frozen.points as MutableList).clear()}
    bad("too few points"){GeoRoute("r",1,listOf(a))};bad("duplicate points"){GeoRoute("r",1,listOf(a,a))};bad("antipodal points"){GeoRoute("r",1,listOf(a,p(0.0,180.0)))};bad("same date line point"){GeoRoute("r",1,listOf(p(0.0,180.0),p(0.0,-180.0)))};bad("bad route ID"){GeoRoute("r\n",1,listOf(a,b))};bad("negative revision"){GeoRoute("r",-1,listOf(a,b))};bad("invalid ambiguity"){route.project(a,-1.0)};bad("zero separation"){route.project(a,0.0,0.0)}
    val now=1000L; val policy=GeoPolicy(60,50.0,100.0)
    fun fix(point:GeoPoint=mid,accuracy:Double?=10.0,time:Long?=990)=Observation(GeoFix(point,accuracy),"gps",time)
    fun assess(o:Observation<GeoFix>?=fix(),r:GeoRoute?=route)=GeoAdvisor.assess(r,o,now,policy)
    v("no route",assess(r=null).state==GeoState.NO_ROUTE);v("no fix",assess(null).state==GeoState.NO_FIX);v("no timestamp",assess(fix(time=null)).state==GeoState.UNKNOWN_TIME);v("stale",assess(fix(time=939)).state==GeoState.STALE);v("exact freshness",assess(fix(time=940)).state==GeoState.NEAR_PLANNED_LINE);v("future",assess(fix(time=1001)).state==GeoState.FUTURE);v("unknown accuracy",assess(fix(accuracy=null)).state==GeoState.UNKNOWN_ACCURACY);v("low accuracy",assess(fix(accuracy=51.0)).state==GeoState.LOW_ACCURACY);v("stale geometry hidden",assess(fix(time=939)).projection==null);v("near",assess().state==GeoState.NEAR_PLANNED_LINE);v("deviation",assess(fix(p(0.01,0.5))).state==GeoState.POSSIBLE_DEVIATION);v("uncertain",assess(fix(p(0.0009,0.5),20.0)).state==GeoState.UNCERTAIN);v("ambiguous",assess(r=loop).state==GeoState.AMBIGUOUS);v("route revision retained",assess().routeRevision==1L);v("source retained",assess().source=="gps")
    v("deviation notice",GeoAdvisor.notice(assess(fix(p(0.01,0.5)))).priority==ReviewPriority.CHECK_NOW);v("near notice not guarantee",GeoAdvisor.notice(assess()).message.contains("не подтверждает"));v("adapter",GeoAdvisor.inspect(route,PositionSource{fix()},now,policy)==assess());v("no source read without route",GeoAdvisor.inspect(null,PositionSource{error("called")},now).state==GeoState.NO_ROUTE)
    bad("negative accuracy"){GeoFix(a,-1.0)};bad("infinite accuracy"){GeoFix(a,Double.POSITIVE_INFINITY)};bad("invalid policy"){GeoPolicy(corridorMeters=0.0)};bad("negative clock"){GeoAdvisor.assess(route,fix(),-1)}
    val points=listOf(GeoWaypoint("b",b),GeoWaypoint("a",a),GeoWaypoint("m",mid));val distances=WaypointAdvisor.distances(fix(),points,now,policy)!!
    v("waypoint nearest",distances.first().id=="m");v("waypoint equal distance",near(distances[1].meters,distances[2].meters));v("waypoint stale",WaypointAdvisor.distances(fix(time=0),points,now)==null);v("waypoint unknown accuracy",WaypointAdvisor.distances(fix(accuracy=null),points,now)==null);v("waypoint no fix",WaypointAdvisor.distances(null,points,now)==null);v("empty waypoints",WaypointAdvisor.distances(fix(),emptyList(),now)!!.isEmpty());bad("duplicate waypoint"){WaypointAdvisor.distances(fix(),listOf(points[0],points[0]),now)}
    val snap=ContextSnapshot(route,fix(p(0.01,0.5)),listOf(EquipmentReading("phone",Observation(10,"manual",990))),null)
    val review=UnifiedContextAdvisor.review(snap,now);v("unified geo priority",review.notices.first().key=="geo:route");v("unified equipment",review.equipment.single().checkRequired);v("unified missing briefing",review.notices.any{it.key=="expedition:missing"});v("unified no fabricated score",review.notices.none{it.key=="score"});v("unified empty",UnifiedContextAdvisor.review(ContextSnapshot(),now).notices.size==2)
    val brief=ExpeditionBrief(listOf(ReviewNotice("geo:route",ReviewPriority.INFORMATION,"test")),emptyList(),null,emptyList());val integrated=UnifiedContextAdvisor.review(snap.copy(expedition=brief),now);v("namespace",integrated.notices.any{it.key=="expedition:geo:route"});v("unique keys",integrated.notices.map{it.key}.distinct().size==integrated.notices.size);v("no missing if present",integrated.notices.none{it.key=="expedition:missing"});bad("duplicate brief keys"){UnifiedContextAdvisor.review(snap.copy(expedition=brief.copy(notices=brief.notices+brief.notices)),now)}
    return n
}
