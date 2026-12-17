import ru.dikora.app.data.core.parseFieldDecimal
import java.math.BigDecimal
fun main() {
  val good = mapOf(".5" to "0.5", " ,5 " to "0.5", ".000001" to "0.000001", "12345678,123456" to "12345678.123456", "0" to "0", (" ".repeat(62)+".5") to "0.5")
  val bad = listOf(".", ",", ".1234567", ",1234567", "123456789", "-.5", "+.5", "1.", "1,2.3", "1e2", "١.٥", " ".repeat(63)+".5")
  val failures = good.filter { (raw,expected) -> parseFieldDecimal(raw) != BigDecimal(expected) }.keys.map {"valid: <$it>"} + bad.filter { parseFieldDecimal(it) != null }.map {"invalid: <$it>"}
  failures.forEach(::println)
  check(failures.isEmpty()) { "${failures.size} failures" }
  println("${good.size+bad.size} PASS")
}