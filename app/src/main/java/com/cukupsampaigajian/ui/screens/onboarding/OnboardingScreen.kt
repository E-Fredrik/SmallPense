package com.cukupsampaigajian.ui.screens.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.cukupsampaigajian.R
import com.cukupsampaigajian.budget.CategoryRepository
import com.cukupsampaigajian.data.repository.AuthProfileRepository
import com.cukupsampaigajian.data.service.NotificationAccessHelper
import kotlinx.coroutines.launch

@Composable
fun OnboardingScreen(
    auth: AuthProfileRepository,
    categories: CategoryRepository,
    onDone: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var payday by rememberSaveable { mutableStateOf("25") }
    var income by rememberSaveable { mutableStateOf("") }
    var daily by rememberSaveable { mutableStateOf("") }
    val list by categories.observeCategories().collectAsState(initial = categories.getCategories())

    val paydayValue = payday.toIntOrNull()
    val incomeValue = income.toLongOrNull()
    val dailyValue = daily.toLongOrNull()
    val valid = paydayValue in 1..28 && (incomeValue ?: 0L) > 0L && (dailyValue ?: 0L) > 0L

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(stringResource(R.string.onboarding_title), style = MaterialTheme.typography.headlineMedium)
        NumberField(payday, { payday = it }, stringResource(R.string.onboarding_payday), 2, paydayValue !in 1..28)
        NumberField(income, { income = it }, stringResource(R.string.onboarding_income), 12, false)
        NumberField(daily, { daily = it }, stringResource(R.string.onboarding_daily), 9, false)

        Text(stringResource(R.string.onboarding_fixed_title), style = MaterialTheme.typography.titleMedium)
        Text(
            stringResource(R.string.onboarding_fixed_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        list.forEach { category ->
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(category.name, style = MaterialTheme.typography.bodyLarge)
                Switch(
                    checked = category.isFixed,
                    onCheckedChange = { categories.setFixed(category.id, it) }
                )
            }
        }

        Text(stringResource(R.string.onboarding_access_title), style = MaterialTheme.typography.titleMedium)
        Text(
            stringResource(R.string.notification_access_rationale),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        OutlinedButton(
            onClick = { NotificationAccessHelper.openNotificationAccessSettings(context) },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
        ) { Text(stringResource(R.string.onboarding_access_action)) }

        Button(
            onClick = {
                scope.launch {
                    auth.saveProfile(paydayValue ?: 25, incomeValue ?: 0L, dailyValue ?: 0L)
                    onDone()
                }
            },
            enabled = valid,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
        ) { Text(stringResource(R.string.onboarding_save)) }
    }
}

@Composable
private fun NumberField(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    maxLength: Int,
    isError: Boolean
) {
    OutlinedTextField(
        value = value,
        onValueChange = { onChange(it.filter(Char::isDigit).take(maxLength)) },
        label = { Text(label) },
        singleLine = true,
        isError = isError,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier.fillMaxWidth()
    )
}
