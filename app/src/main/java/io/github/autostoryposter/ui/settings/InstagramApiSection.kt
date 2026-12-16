package io.github.autostoryposter.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import io.github.autostoryposter.R
import io.github.autostoryposter.data.model.InstagramMethod
import io.github.autostoryposter.data.settings.AppSettings
import io.github.autostoryposter.data.settings.SettingsRepository
import io.github.autostoryposter.graph.GraphApiClient
import io.github.autostoryposter.graph.SecureStore
import io.github.autostoryposter.ui.appViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface ConnectionState {
    data object Idle : ConnectionState
    data object Testing : ConnectionState
    data class Ok(val account: String) : ConnectionState
    data class Error(val message: String) : ConnectionState
}

class InstagramApiViewModel(
    private val settings: SettingsRepository,
    private val secure: SecureStore,
    private val client: GraphApiClient,
) : ViewModel() {
    private val _token = MutableStateFlow("")
    val token: StateFlow<String> = _token.asStateFlow()

    private val _state = MutableStateFlow<ConnectionState>(ConnectionState.Idle)
    val state: StateFlow<ConnectionState> = _state.asStateFlow()

    init {
        viewModelScope.launch { _token.value = withContext(Dispatchers.IO) { secure.accessToken.orEmpty() } }
    }

    fun setUserId(id: String) = viewModelScope.launch {
        settings.update { it.copy(igUserId = id.trim(), graphConnected = false, instagramMethod = InstagramMethod.INTENT) }
    }

    fun setToken(token: String) {
        _token.value = token
        viewModelScope.launch {
            withContext(Dispatchers.IO) { secure.accessToken = token.trim() }
            settings.update { it.copy(graphConnected = false, instagramMethod = InstagramMethod.INTENT) }
        }
    }

    fun test(userId: String) {
        _state.value = ConnectionState.Testing
        viewModelScope.launch {
            val result = client.testConnection(userId, _token.value)
            _state.value = result.fold(
                onSuccess = { ConnectionState.Ok(it) },
                onFailure = { ConnectionState.Error(it.message ?: it.javaClass.simpleName) },
            )
            settings.update { it.copy(graphConnected = result.isSuccess) }
        }
    }

    fun setMethod(method: InstagramMethod) = viewModelScope.launch { settings.update { it.copy(instagramMethod = method) } }
}

/** Instagram method choice + Graph API connection (stage 6 skeleton). */
@Composable
fun InstagramApiSection(settings: AppSettings) {
    val vm = appViewModel { InstagramApiViewModel(it.settings, it.secureStore, it.graphApi) }
    val token by vm.token.collectAsStateWithLifecycle()
    val state by vm.state.collectAsStateWithLifecycle()
    var showApi by rememberSaveable { mutableStateOf(settings.graphConnected) }
    var userId by rememberSaveable { mutableStateOf(settings.igUserId) }

    HorizontalDivider()
    Text(stringResource(R.string.instagram_method), style = MaterialTheme.typography.titleSmall)
    RadioRow(
        selected = settings.instagramMethod == InstagramMethod.INTENT,
        title = stringResource(R.string.instagram_method_phone),
        description = stringResource(R.string.instagram_method_phone_desc),
        onClick = { vm.setMethod(InstagramMethod.INTENT) },
    )
    RadioRow(
        selected = settings.instagramMethod == InstagramMethod.GRAPH_API,
        title = stringResource(R.string.instagram_method_api),
        description = stringResource(
            if (settings.graphConnected) R.string.instagram_method_api_desc else R.string.instagram_method_api_disconnected
        ),
        enabled = settings.graphConnected,
        onClick = { vm.setMethod(InstagramMethod.GRAPH_API) },
    )
    if (!showApi) {
        OutlinedButton(onClick = { showApi = true }, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.instagram_api_connect))
        }
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = userId,
            onValueChange = { v -> userId = v.filter(Char::isDigit); vm.setUserId(userId) },
            label = { Text(stringResource(R.string.instagram_api_user_id)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = token,
            onValueChange = vm::setToken,
            label = { Text(stringResource(R.string.instagram_api_token)) },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedButton(
            onClick = { vm.test(userId) },
            enabled = userId.isNotBlank() && token.isNotBlank() && state != ConnectionState.Testing,
            modifier = Modifier.fillMaxWidth(),
        ) { Text(stringResource(R.string.instagram_api_test)) }
        when (val s = state) {
            ConnectionState.Idle -> Unit
            ConnectionState.Testing -> Text(stringResource(R.string.instagram_api_testing))
            is ConnectionState.Ok -> Text(stringResource(R.string.instagram_api_ok, s.account))
            is ConnectionState.Error -> Text(
                stringResource(R.string.instagram_api_error, s.message),
                color = MaterialTheme.colorScheme.error,
            )
        }
        Text(stringResource(R.string.instagram_api_note), style = MaterialTheme.typography.bodySmall)
    }
}
