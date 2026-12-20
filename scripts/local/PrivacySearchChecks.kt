import ru.dikora.app.data.ai.sanitizeAiText
import ru.dikora.app.data.search.*
import ru.dikora.app.data.community.*
fun main() {
 var passed=0; var failed=0
 fun test(name: String, block: () -> Unit) { try { block(); passed++; println("PASS $name") } catch(e: Throwable) { failed++; println("FAIL $name: ${e.message}") } }
 fun hidden(raw: String, secret: String) { check(!sanitizeAiText(raw).contains(secret)) }
 fun searchHidden(raw: String, secret: String) { check(!sanitizeText(raw).contains(secret)); check(globalSearchRelevance(normalizeGlobalSearch(secret), "Заметка", listOf(raw)) == null) }
 for (point in listOf("64.73°, 177.51°", "66,16° с. ш., 169,81° з. д.", "90.00° С.Ш. 180.00° В.Д.", "-89.99°; -179.99°")) {
  test("coordinate redaction and share warning $point") {
   val raw = "Стоянка $point!"
   check(sanitizeAiText(raw) == "Стоянка [координаты скрыты]!")
   check(sanitizeText(raw) == "Стоянка [координаты скрыты]!")
   check(ShareTextWarning.COORDINATES in communityShareWarnings(raw))
  }
 }
 test("single temperature stays readable") { check(sanitizeAiText("Вода 10.50°") == "Вода 10.50°") }
 test("AI whitespace coordinates") { hidden("Точка 55.1234 37.1234", "55.1234") }
 test("AI newline coordinates") { hidden("Точка 55.1234\n37.1234", "55.1234") }
 test("AI dotted phone") { hidden("Телефон +7.999.123.45.67", "999.123") }
 test("AI unicode email") { hidden("Почта имя@пример.рф", "пример.рф") }
 test("AI bearer token") { hidden("Authorization: Bearer abc123XYZ", "abc123XYZ") }
 test("AI quoted secret") { hidden("password: \"first second\"", "second") }
 test("AI ISO date preserved") { check(sanitizeAiText("Выезд 2026-12-11") == "Выезд 2026-12-11") }
 test("search hemispheric coordinates") { searchHidden("55.1234° N, 37.1234° E", "55.1234") }
 test("search DMS coordinates") { searchHidden("55° 45′ 12″ N; 37° 36′ 15″ E", "45′") }
 test("search newline coordinates") { searchHidden("55.1234\n37.1234", "55.1234") }
 test("search explicit API key") { searchHidden("api_key=abc123XYZ", "abc123XYZ") }
 test("search bearer token") { searchHidden("Authorization: Bearer abc123XYZ", "abc123XYZ") }
 test("community hemispheric warning") { check(ShareTextWarning.COORDINATES in communityShareWarnings("55.1234° N, 37.1234° E")) }
 test("community newline warning") { check(ShareTextWarning.COORDINATES in communityShareWarnings("55.1234\n37.1234")) }
 test("community dotted phone warning") { check(ShareTextWarning.CONTACT in communityShareWarnings("+7.999.123.45.67")) }
 test("community date not phone") { check(communityShareWarnings("Выезд 2026-12-11").isEmpty()) }
 test("plain Russian stays readable") { val x="Ключевой фактор. Токенизация текста. Поход в лес."; check(sanitizeAiText(x)==x); check(sanitizeText(x)==x) }
 test("AI explicit and legacy labels") { check(sanitizeAiText("пароль exampleSecret")=="пароль: [скрыто]"); check(sanitizeAiText("token=exampleSecret")=="token: [скрыто]") }
 test("AI idempotence") { val x=sanitizeAiText("api key: secret; 55.12, 37.12; test@example.org"); check(sanitizeAiText(x)==x) }
 test("search existing coordinate and date behavior") { searchHidden("55.12 37.12", "55.12"); check(globalSearchRelevance("2026-12-11","2026-12-11",emptyList())==0) }
 test("community sharing still explicit and unchanged") { val x=CommunityDraft(title=" Заметка ",body=" 55.12 37.12 ",region="private"); check(communityTextShare(x)=="Заметка\n\n55.12 37.12") }
 test("AI hides before truncation") { val x=sanitizeAiText("пароль: superlongsecret", 12); check(!x.contains("super")); check(x.length<=12) }
 test("coordinate before sentence punctuation") { check(sanitizeAiText("Точка 55.1234, 37.1234.")=="Точка [координаты скрыты]."); check(sanitizeText("Точка 55.1234, 37.1234.")=="Точка [координаты скрыты].") }
 test("quoted secret escaped quote") { hidden("password: \"first\\\" second\"", "second") }
 test("unclosed quoted secret") { hidden("password: \"first second", "second") }
 test("global search does not hide unlabeled ordinary key") { check(sanitizeText("ключ к палатке")=="ключ к палатке") }
 test("AI multiline explicit secret") { hidden("password:\nexampleSecret", "exampleSecret") }
 test("AI multiline legacy secret") { hidden("пароль\nexampleSecret", "exampleSecret") }
 test("search JSON quoted key") { searchHidden("{\"api_key\": \"abc123XYZ\"}", "abc123XYZ") }
 test("multiline phone remains masked in global search") { searchHidden("Телефон +7 999\n123-45-67", "999"); hidden("Телефон +7 999\n123-45-67", "999") }
 test("access token") { hidden("access_token=secretABC", "secretABC"); searchHidden("access_token=secretABC", "secretABC") }
 test("refresh token JSON") { hidden("{\"refresh_token\":\"secretABC\"}", "secretABC"); searchHidden("{\"refresh_token\":\"secretABC\"}", "secretABC") }
 test("client secret") { hidden("client_secret: secretABC", "secretABC"); searchHidden("client_secret: secretABC", "secretABC") }
 test("basic auth") { hidden("Authorization: Basic dXNlcjpwYXNz", "dXNlcjpwYXNz"); searchHidden("Authorization: Basic dXNlcjpwYXNz", "dXNlcjpwYXNz") }
 test("share credential warning") { check(ShareTextWarning.CREDENTIAL in communityShareWarnings("client_secret: secretABC")); check(ShareTextWarning.CREDENTIAL in communityShareWarnings("Authorization: Basic dXNlcjpwYXNz")) }
 test("share password warning") { check(ShareTextWarning.CREDENTIAL in communityShareWarnings("пароль: secretABC")); check(ShareTextWarning.CREDENTIAL in communityShareWarnings("Bearer secretABC")) }
 test("ordinary text not credentials") { check(ShareTextWarning.CREDENTIAL !in communityShareWarnings("Ключ от палатки. Basic план. токенизация.")) }
 test("expanded redaction idempotence") { val x=sanitizeAiText("access_token=secretABC; Authorization: Basic dXNlcjpwYXNz"); check(sanitizeAiText(x)==x) }
 test("folded Basic header") { hidden("Authorization:\n Basic dXNlcjpwYXNz", "dXNlcjpwYXNz"); searchHidden("Authorization:\n Basic dXNlcjpwYXNz", "dXNlcjpwYXNz") }
 test("folded Bearer header") { hidden("Authorization: Bearer\n secretABC", "secretABC"); searchHidden("Authorization: Bearer\n secretABC", "secretABC") }
 test("JSON Basic authorization") { hidden("{\"Authorization\":\"Basic dXNlcjpwYXNz\"}", "dXNlcjpwYXNz"); searchHidden("{\"Authorization\":\"Basic dXNlcjpwYXNz\"}", "dXNlcjpwYXNz") }
 test("JSON Bearer authorization") { hidden("{\"Authorization\":\"Bearer secretABC\"}", "secretABC") }
 test("URL userinfo without domain suffix") { hidden("https://user:secretABC@localhost/path", "secretABC"); searchHidden("https://user:secretABC@localhost/path", "secretABC") }
 test("URL encoded password") { hidden("https://user:secret%40ABC@host/path", "secret%40ABC") }
 test("URL credential warning") { check(ShareTextWarning.CREDENTIAL in communityShareWarnings("https://user:secretABC@localhost/path")) }
 test("JSON authorization warning") { check(ShareTextWarning.CREDENTIAL in communityShareWarnings("{\"Authorization\":\"Basic dXNlcjpwYXNz\"}")) }
 test("folded header warning") { check(ShareTextWarning.CREDENTIAL in communityShareWarnings("Authorization: Bearer\n secretABC")) }
 test("ordinary URL preserved") { val x="https://example.org/path"; check(sanitizeAiText(x)==x); check(ShareTextWarning.CREDENTIAL !in communityShareWarnings(x)) }
 test("new masks idempotent") { for (raw in listOf("https://user:secretABC@localhost/path", "{\"Authorization\":\"Basic dXNlcjpwYXNz\"}", "Authorization: Bearer\n secretABC")) { val x=sanitizeAiText(raw); check(sanitizeAiText(x)==x) } }
 test("long quoted secret does not exhaust stack") { hidden("password: \"" + "a".repeat(32000) + " secretTAIL\"", "secretTAIL") }
 test("long escaped quoted secret does not exhaust stack") { hidden("password: \"" + "a\\\"".repeat(10000) + " secretTAIL\"", "secretTAIL") }
 test("long unclosed quoted secret does not exhaust stack") { hidden("password: '" + "a".repeat(32000) + " secretTAIL", "secretTAIL") }
 test("URL key parameter hidden") { hidden("https://example.org/?key=secretABC&mode=map", "secretABC"); searchHidden("https://example.org/?key=secretABC&mode=map", "secretABC") }
 test("URL fragment token hidden") { hidden("https://example.org/#access_token=secretABC", "secretABC") }
 test("OAuth code masked in URL") { hidden("https://example.org/?code=secretABC&state=abc", "secretABC") }
 test("signed URL signature masked") { hidden("https://example.org/?X-Amz-Signature=secretABC", "secretABC") }
 test("API key header masked") { hidden("X-API-Key: secretABC", "secretABC"); searchHidden("X-API-Key: secretABC", "secretABC") }
 test("API key JSON header masked") { hidden("{\"X-API-Key\": \"secretABC\"}", "secretABC") }
 test("URL and header credential warnings") { check(ShareTextWarning.CREDENTIAL in communityShareWarnings("https://example.org/?key=secretABC")); check(ShareTextWarning.CREDENTIAL in communityShareWarnings("X-API-Key: secretABC")) }
 test("normal query remains readable") { val x="https://example.org/?region=moscow&mode=map"; check(sanitizeAiText(x)==x); check(ShareTextWarning.CREDENTIAL !in communityShareWarnings(x)) }
 test("new URL masks idempotent") { for(raw in listOf("https://example.org/?key=secretABC&mode=map", "https://example.org/#access_token=secretABC", "X-API-Key: secretABC")) { val x=sanitizeAiText(raw); check(sanitizeAiText(x)==x) } }
 println("Privacy/search: $passed scenarios passed, $failed failed"); check(failed==0)
}
