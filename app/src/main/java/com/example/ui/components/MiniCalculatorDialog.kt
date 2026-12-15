package com.example.ui.components

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import java.math.BigDecimal
import java.math.RoundingMode

@Composable
fun MiniCalculatorDialog(
    initialAmount: String,
    accentColor: Color,
    onDismiss: () -> Unit,
    onApplyResult: (String) -> Unit
) {
    val context = LocalContext.current
    val initialExpression = remember(initialAmount) {
        val parsed = initialAmount.trim().toDoubleOrNull()
        if (parsed != null && !parsed.isNaN() && !parsed.isInfinite() && parsed > 0.0) {
            formatCalculatorNumber(parsed)
        } else {
            ""
        }
    }

    var expression by remember { mutableStateOf(initialExpression) }
    var justEvaluated by remember { mutableStateOf(false) }

    val evalResult = remember(expression) {
        val trimmed = stripTrailingOperators(expression)
        if (trimmed.isEmpty()) {
            EvalResult.Empty
        } else {
            val computed = evaluateCalculatorExpression(trimmed)
            if (computed == null) EvalResult.Error else EvalResult.Success(computed)
        }
    }

    fun appendDigit(digit: String) {
        if (justEvaluated) {
            expression = digit
            justEvaluated = false
            return
        }
        val currentToken = expression.split('+', '-', '×', '÷').lastOrNull().orEmpty()
        if (currentToken == "0" && digit == "0") return
        if (currentToken == "0" && digit != ".") {
            expression = expression.dropLast(1) + digit
        } else {
            expression += digit
        }
    }

    fun appendDecimal() {
        if (justEvaluated) {
            expression = "0."
            justEvaluated = false
            return
        }
        val lastChar = expression.lastOrNull()
        if (expression.isEmpty() || isOperatorChar(lastChar)) {
            expression += "0."
            return
        }
        val currentToken = expression.split('+', '-', '×', '÷').lastOrNull().orEmpty()
        if (!currentToken.contains('.')) {
            expression += "."
        }
    }

    fun appendOperator(op: Char) {
        justEvaluated = false
        if (expression.isEmpty()) {
            if (op == '-') {
                expression = "-"
            }
            return
        }
        val lastChar = expression.last()
        if (isOperatorChar(lastChar)) {
            if (expression.length == 1 && expression[0] == '-') {
                if (op != '-') expression = ""
                return
            }
            expression = expression.dropLast(1) + op
        } else if (lastChar == '.') {
            expression = expression + "0" + op
        } else {
            expression += op
        }
    }

    fun evaluateNow() {
        val trimmed = stripTrailingOperators(expression)
        if (trimmed.isEmpty()) return
        val result = evaluateCalculatorExpression(trimmed)
        if (result == null) {
            Toast.makeText(context, context.getString(R.string.calc_divide_zero_error), Toast.LENGTH_SHORT).show()
            return
        }
        expression = formatCalculatorNumber(result)
        justEvaluated = true
    }

    fun applyToField() {
        val trimmed = stripTrailingOperators(expression)
        if (trimmed.isEmpty()) {
            Toast.makeText(context, context.getString(R.string.calc_invalid_amount), Toast.LENGTH_SHORT).show()
            return
        }
        val result = evaluateCalculatorExpression(trimmed)
        if (result == null) {
            Toast.makeText(context, context.getString(R.string.calc_divide_zero_error), Toast.LENGTH_SHORT).show()
            return
        }
        if (result <= 0.0) {
            Toast.makeText(context, context.getString(R.string.calc_invalid_amount), Toast.LENGTH_SHORT).show()
            return
        }
        onApplyResult(formatCalculatorNumber(result))
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth(0.86f)
                .widthIn(max = 330.dp)
                .testTag("mini_calculator_dialog"),
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, accentColor.copy(alpha = 0.25f)),
            elevation = CardDefaults.cardElevation(defaultElevation = 12.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.mini_calculator_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = accentColor
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(32.dp)
                            .testTag("calc_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = stringResource(R.string.calc_cancel),
                            tint = Color(0xFF64748B),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                // Display Box
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(accentColor.copy(alpha = 0.06f))
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalAlignment = Alignment.End
                ) {
                    Text(
                        text = expression.ifEmpty { "0" },
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color(0xFF475569),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.End,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("calc_expression_text")
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    val previewText = when (val r = evalResult) {
                        is EvalResult.Empty -> "৳ 0"
                        is EvalResult.Error -> stringResource(R.string.calc_error_label)
                        is EvalResult.Success -> "৳ ${formatCalculatorNumber(r.value)}"
                    }
                    Text(
                        text = previewText,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (evalResult is EvalResult.Error) MaterialTheme.colorScheme.error else Color(0xFF0F172A),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.End,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("calc_result_preview")
                    )
                }

                // Keypad
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    // Row 1: C, Backspace, ÷, ×
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CalcKeyButton(
                            label = "C",
                            containerColor = Color(0xFFFEE2E2),
                            contentColor = Color(0xFFB91C1C),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("calc_btn_clear"),
                            onClick = {
                                expression = ""
                                justEvaluated = false
                            }
                        )
                        Surface(
                            onClick = {
                                justEvaluated = false
                                if (expression.isNotEmpty()) {
                                    expression = expression.dropLast(1)
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFFDCEBFF),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("calc_btn_backspace")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Backspace,
                                    contentDescription = stringResource(R.string.cd_calc_backspace),
                                    tint = Color(0xFF334155),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        CalcKeyButton(
                            label = "÷",
                            containerColor = accentColor.copy(alpha = 0.12f),
                            contentColor = accentColor,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("calc_btn_divide"),
                            onClick = { appendOperator('÷') }
                        )
                        CalcKeyButton(
                            label = "×",
                            containerColor = accentColor.copy(alpha = 0.12f),
                            contentColor = accentColor,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("calc_btn_multiply"),
                            onClick = { appendOperator('×') }
                        )
                    }

                    // Row 2: 7, 8, 9, -
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CalcKeyButton("7", Modifier.weight(1f).testTag("calc_btn_7")) { appendDigit("7") }
                        CalcKeyButton("8", Modifier.weight(1f).testTag("calc_btn_8")) { appendDigit("8") }
                        CalcKeyButton("9", Modifier.weight(1f).testTag("calc_btn_9")) { appendDigit("9") }
                        CalcKeyButton(
                            label = "−",
                            containerColor = accentColor.copy(alpha = 0.14f),
                            contentColor = accentColor,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("calc_btn_minus"),
                            onClick = { appendOperator('-') }
                        )
                    }

                    // Row 3: 4, 5, 6, +
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CalcKeyButton("4", Modifier.weight(1f).testTag("calc_btn_4")) { appendDigit("4") }
                        CalcKeyButton("5", Modifier.weight(1f).testTag("calc_btn_5")) { appendDigit("5") }
                        CalcKeyButton("6", Modifier.weight(1f).testTag("calc_btn_6")) { appendDigit("6") }
                        CalcKeyButton(
                            label = "+",
                            containerColor = accentColor.copy(alpha = 0.14f),
                            contentColor = accentColor,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("calc_btn_plus"),
                            onClick = { appendOperator('+') }
                        )
                    }

                    // Row 4: 1, 2, 3, =
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CalcKeyButton("1", Modifier.weight(1f).testTag("calc_btn_1")) { appendDigit("1") }
                        CalcKeyButton("2", Modifier.weight(1f).testTag("calc_btn_2")) { appendDigit("2") }
                        CalcKeyButton("3", Modifier.weight(1f).testTag("calc_btn_3")) { appendDigit("3") }
                        CalcKeyButton(
                            label = "=",
                            containerColor = Color(0xFFDCEBFF),
                            contentColor = Color(0xFF163B8A),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("calc_btn_equals"),
                            onClick = { evaluateNow() }
                        )
                    }

                    // Row 5: 0, ., Apply Result
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CalcKeyButton("0", Modifier.weight(1f).testTag("calc_btn_0")) { appendDigit("0") }
                        CalcKeyButton(".", Modifier.weight(1f).testTag("calc_btn_dot")) { appendDecimal() }
                        Button(
                            onClick = { applyToField() },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = accentColor,
                                contentColor = Color.White
                            ),
                            contentPadding = PaddingValues(horizontal = 10.dp),
                            modifier = Modifier
                                .weight(2f)
                                .height(48.dp)
                                .testTag("calc_apply_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.size(4.dp))
                            Text(
                                text = stringResource(R.string.calc_apply),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CalcKeyButton(
    label: String,
    modifier: Modifier = Modifier,
    containerColor: Color = Color(0xFFFFFFFF),
    contentColor: Color = Color(0xFF0F172A),
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = containerColor,
        border = BorderStroke(1.dp, Color(0xFFB5D0FF)),
        modifier = modifier.height(48.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = contentColor
            )
        }
    }
}

private sealed interface EvalResult {
    data object Empty : EvalResult
    data object Error : EvalResult
    data class Success(val value: Double) : EvalResult
}

private fun isOperatorChar(c: Char?): Boolean = c == '+' || c == '-' || c == '×' || c == '÷'

private fun stripTrailingOperators(expr: String): String {
    var result = expr.trim()
    while (result.isNotEmpty() && (isOperatorChar(result.last()) || result.last() == '.')) {
        result = result.dropLast(1)
    }
    return result
}

internal fun evaluateCalculatorExpression(rawExpression: String): Double? {
    val expr = rawExpression.replace(" ", "").replace('*', '×').replace('/', '÷')
    if (expr.isEmpty()) return null

    val numbers = mutableListOf<Double>()
    val operators = mutableListOf<Char>()
    var i = 0
    val token = StringBuilder()

    while (i < expr.length) {
        val ch = expr[i]
        val isUnarySign = (ch == '-' || ch == '+') && (i == 0 || isOperatorChar(expr[i - 1]))
        if (ch.isDigit() || ch == '.' || isUnarySign) {
            token.append(ch)
        } else if (isOperatorChar(ch)) {
            val num = token.toString().toDoubleOrNull() ?: return null
            numbers.add(num)
            token.clear()
            operators.add(ch)
        } else {
            return null
        }
        i++
    }

    if (token.isNotEmpty()) {
        val num = token.toString().toDoubleOrNull() ?: return null
        numbers.add(num)
    }

    if (numbers.isEmpty() || numbers.size != operators.size + 1) return null

    // First pass: × and ÷
    val reducedNumbers = mutableListOf(numbers[0])
    val reducedOps = mutableListOf<Char>()
    for (idx in operators.indices) {
        val op = operators[idx]
        val nextNum = numbers[idx + 1]
        if (op == '×' || op == '÷') {
            val prev = reducedNumbers.removeAt(reducedNumbers.lastIndex)
            val res = if (op == '×') {
                prev * nextNum
            } else {
                if (nextNum == 0.0) return null
                prev / nextNum
            }
            reducedNumbers.add(res)
        } else {
            reducedOps.add(op)
            reducedNumbers.add(nextNum)
        }
    }

    // Second pass: + and -
    var total = reducedNumbers[0]
    for (idx in reducedOps.indices) {
        val op = reducedOps[idx]
        val nextNum = reducedNumbers[idx + 1]
        total = if (op == '+') total + nextNum else total - nextNum
    }

    if (total.isNaN() || total.isInfinite()) return null
    return total
}

internal fun formatCalculatorNumber(value: Double): String {
    if (value.isNaN() || value.isInfinite()) return "0"
    val rounded = BigDecimal.valueOf(value)
        .setScale(2, RoundingMode.HALF_UP)
        .stripTrailingZeros()
    return if (rounded.compareTo(BigDecimal.ZERO) == 0) "0" else rounded.toPlainString()
}
