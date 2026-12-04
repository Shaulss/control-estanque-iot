package com.example.sensoragua

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

// Paleta personalizada (Azul marino, celeste agua y acentos dorados)
private val AzulMarino = Color(0xFF0F2942)
private val AzulAgua = Color(0xFF1E88E5)
private val Dorado = Color(0xFFD4AF37)
private val FondoGris = Color(0xFFF3F6FA)
private val VerdeActivo = Color(0xFF2E7D32)
private val RojoAlerta = Color(0xFFC62828)
private val AmbarAviso = Color(0xFFEF6C00)

// UUID estándar para módulos Bluetooth Serial SPP (HC-05 / HC-06)
private val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")

// Capacidad del recipiente calibrado en Arduino (3.0 litros útiles)
private const val CAPACIDAD_LITROS = 3.0f

// Credenciales locales autorizadas (ISO 27400 - modo offline/Bluetooth)
private const val CORREO_AUTORIZADO = "admin@sensoragua.cl"
private const val CLAVE_AUTORIZADA = "123456"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            MaterialTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = FondoGris
                ) {
                    AppSensorAgua()
                }
            }
        }
    }
}

@Composable
fun AppSensorAgua() {
    var sesionIniciada by rememberSaveable { mutableStateOf(false) }

    if (!sesionIniciada) {
        PantallaLoginLocal(
            onLoginExitoso = { sesionIniciada = true }
        )
    } else {
        PantallaSensorAguaBluetooth(
            onCerrarSesion = { sesionIniciada = false }
        )
    }
}

@Composable
fun PantallaLoginLocal(onLoginExitoso: () -> Unit) {
    var correo by rememberSaveable { mutableStateOf(CORREO_AUTORIZADO) }
    var clave by rememberSaveable { mutableStateOf("") }
    var mensajeError by rememberSaveable { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Control de Estanque",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = AzulMarino
                )
                Text(
                    text = "Acceso autorizado IoT (ISO 27400)",
                    fontSize = 13.sp,
                    color = Color.Gray
                )

                OutlinedTextField(
                    value = correo,
                    onValueChange = {
                        correo = it
                        mensajeError = null
                    },
                    label = { Text("Correo electrónico") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )

                OutlinedTextField(
                    value = clave,
                    onValueChange = {
                        clave = it
                        mensajeError = null
                    },
                    label = { Text("Contraseña") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )

                if (mensajeError != null) {
                    Text(
                        text = mensajeError!!,
                        color = RojoAlerta,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                Button(
                    onClick = {
                        val emailLimpio = correo.trim()
                        if (emailLimpio.isEmpty() || clave.isEmpty()) {
                            mensajeError = "Ingresa correo y contraseña."
                        } else if (
                            emailLimpio.equals(CORREO_AUTORIZADO, ignoreCase = true) &&
                            clave == CLAVE_AUTORIZADA
                        ) {
                            mensajeError = null
                            onLoginExitoso()
                        } else {
                            mensajeError = "Credenciales inválidas."
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AzulMarino,
                        contentColor = Color.White
                    )
                ) {
                    Text(
                        text = "Iniciar Sesión",
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                }
            }
        }
    }
}

@SuppressLint("MissingPermission")
@Composable
fun PantallaSensorAguaBluetooth(onCerrarSesion: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var porcentaje by rememberSaveable { mutableIntStateOf(0) }
    var mensaje by rememberSaveable { mutableStateOf("Esperando datos...") }
    var modo by rememberSaveable { mutableStateOf("A") }
    var bombaActiva by rememberSaveable { mutableIntStateOf(0) }
    var estadoConexion by rememberSaveable { mutableStateOf("Desconectado") }
    val nombreDispositivo = "HC-05"

    val historialEventos = remember { mutableStateListOf<String>() }

    var socketActual by remember { mutableStateOf<BluetoothSocket?>(null) }
    var outputStreamActual by remember { mutableStateOf<OutputStream?>(null) }
    var intentoConexion by rememberSaveable { mutableIntStateOf(0) }

    fun registrarEvento(texto: String) {
        val hora = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
        historialEventos.add(0, "[$hora]$texto")
        if (historialEventos.size > 25) {
            historialEventos.removeAt(historialEventos.lastIndex)
        }
    }

    val permisosRequeridos = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(
                Manifest.permission.BLUETOOTH_CONNECT,
                Manifest.permission.BLUETOOTH_SCAN
            )
        } else {
            arrayOf(
                Manifest.permission.BLUETOOTH,
                Manifest.permission.BLUETOOTH_ADMIN
            )
        }
    }

    var tienePermisos by remember {
        mutableStateOf(
            permisosRequeridos.all {
                ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
            }
        )
    }

    val launcherPermisos = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { resultados ->
        tienePermisos = resultados.values.all { it }
        if (tienePermisos) {
            intentoConexion++
        } else {
            estadoConexion = "Error: Sin permiso BT"
            registrarEvento("Permiso de Bluetooth denegado.")
        }
    }

    LaunchedEffect(Unit) {
        if (!tienePermisos) {
            launcherPermisos.launch(permisosRequeridos)
        }
    }

    DisposableEffect(tienePermisos, intentoConexion) {
        if (!tienePermisos) {
            onDispose { }
        } else {
            var activo = true
            val job = scope.launch(Dispatchers.IO) {
                try {
                    withContext(Dispatchers.Main) {
                        estadoConexion = "Conectando..."
                    }

                    val bluetoothManager =
                        context.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
                    val adapter: BluetoothAdapter? = bluetoothManager.adapter

                    if (adapter == null || !adapter.isEnabled) {
                        withContext(Dispatchers.Main) {
                            estadoConexion = "Error: Activa Bluetooth"
                            registrarEvento("Bluetooth del celular apagado.")
                        }
                        return@launch
                    }

                    val dispositivo = adapter.bondedDevices?.firstOrNull {
                        it.name.equals(nombreDispositivo, ignoreCase = true)
                    }

                    if (dispositivo == null) {
                        withContext(Dispatchers.Main) {
                            estadoConexion = "Error: Vincula $nombreDispositivo"
                            registrarEvento("HC-05 no encontrado en dispositivos vinculados.")
                        }
                        return@launch
                    }

                    socketActual?.close()
                    val socket = dispositivo.createRfcommSocketToServiceRecord(SPP_UUID)
                    socket.connect()

                    socketActual = socket
                    outputStreamActual = socket.outputStream

                    withContext(Dispatchers.Main) {
                        estadoConexion = "Conectado"
                        registrarEvento("Conectado correctamente al estanque ($nombreDispositivo).")
                    }

                    var bombaAnterior = -1
                    var modoAnterior = ""
                    var mensajeAnterior = ""

                    val reader = BufferedReader(InputStreamReader(socket.inputStream))
                    while (activo && socket.isConnected) {
                        val linea = reader.readLine() ?: break
                        val partes = linea.trim().split("|")
                        if (partes.size == 4) {
                            val pct = partes[0].toIntOrNull()
                            val bmp = partes[1].toIntOrNull()
                            val md = partes[2].trim()
                            val msg = partes[3].trim()

                            withContext(Dispatchers.Main) {
                                val pctLimpio = (pct ?: porcentaje).coerceIn(0, 100)
                                val bmpLimpio = bmp ?: bombaActiva
                                val mdLimpio = if (md == "A" || md == "M") md else modo
                                val msgLimpio = if (msg.isNotEmpty()) msg else mensaje

                                if (modoAnterior.isNotEmpty() && mdLimpio != modoAnterior) {
                                    val nombreModo = if (mdLimpio == "A") "AUTOMÁTICO" else "MANUAL"
                                    registrarEvento("Cambio de operación a modo $nombreModo.")
                                }
                                if (bombaAnterior != -1 && bmpLimpio != bombaAnterior) {
                                    val origenAccion = if (mdLimpio == "A") "automático" else "manual"
                                    if (bmpLimpio == 1) {
                                        registrarEvento("Bomba ENCENDIDA ($origenAccion) al$pctLimpio%.")
                                    } else {
                                        registrarEvento("Bomba APAGADA ($origenAccion) al$pctLimpio%.")
                                    }
                                }
                                if (mensajeAnterior.isNotEmpty() && msgLimpio != mensajeAnterior) {
                                    registrarEvento("Nivel $pctLimpio\% ->$msgLimpio")
                                }

                                bombaAnterior = bmpLimpio
                                modoAnterior = mdLimpio
                                mensajeAnterior = msgLimpio

                                porcentaje = pctLimpio
                                bombaActiva = bmpLimpio
                                modo = mdLimpio
                                mensaje = msgLimpio
                            }
                        }
                    }
                } catch (_: Exception) {
                    if (activo) {
                        withContext(Dispatchers.Main) {
                            estadoConexion = "Desconectado"
                            registrarEvento("Conexión Bluetooth perdida con el dispositivo.")
                        }
                    }
                }
            }

            onDispose {
                activo = false
                job.cancel()
                try {
                    socketActual?.close()
                } catch (_: Exception) {
                }
                socketActual = null
                outputStreamActual = null
            }
        }
    }

    fun enviarComandoBluetooth(comando: String, descripcionLog: String) {
        val out = outputStreamActual
        if (out == null || estadoConexion != "Conectado") {
            estadoConexion = "Error: No conectado"
            registrarEvento("No se pudo enviar '$descripcionLog': sin conexión.")
            return
        }
        registrarEvento("App envió: $descripcionLog")
        scope.launch(Dispatchers.IO) {
            try {
                out.write(comando.toByteArray())
                out.flush()
            } catch (_: Exception) {
                withContext(Dispatchers.Main) {
                    estadoConexion = "Desconectado"
                }
            }
        }
    }

    val faltaPorcentaje = (100 - porcentaje).coerceIn(0, 100)
    val litrosActuales = (porcentaje / 100f) * CAPACIDAD_LITROS
    val litrosFaltantes = (CAPACIDAD_LITROS - litrosActuales).coerceAtLeast(0f)

    val resumenTiempoReal = when {
        estadoConexion != "Conectado" ->
            "Dispositivo sin enlace activo. Pulsa 'Conectar' para recibir telemetría en vivo."
        porcentaje == 100 ->
            "Estanque al 100% (${String.format(Locale.US, "%.2f", litrosActuales)} L). Llenado completo, bomba apagada."
        bombaActiva == 1 && modo == "A" ->
            "Llenando automáticamente al $porcentaje%. Falta $faltaPorcentaje\% (${String.format(Locale.US, "%.2f", litrosFaltantes)} L) para completar los 3.0 L."
        bombaActiva == 1 && modo == "M" ->
            "Llenado manual activo al $porcentaje%. Falta $faltaPorcentaje\% (${String.format(Locale.US, "%.2f", litrosFaltantes)} L) para llenarse."
        porcentaje <= 15 ->
            "¡ALERTA CRÍTICA ($porcentaje\%)! Quedan ${String.format(Locale.US, "%.2f", litrosActuales)} L y falta $faltaPorcentaje% para llenarse."
        else ->
            "Nivel estable al $porcentaje\% (${String.format(Locale.US, "%.2f", litrosActuales)} L). Falta $faltaPorcentaje\% (${String.format(Locale.US, "%.2f", litrosFaltantes)} L) para llenarse."
    }

    val nivelAnimado by animateFloatAsState(
        targetValue = porcentaje / 100f,
        label = "nivelAgua"
    )

    val colorNivel = when {
        porcentaje <= 15 -> RojoAlerta
        porcentaje <= 30 -> AmbarAviso
        else -> AzulAgua
    }

    val colorConexion = when {
        estadoConexion == "Conectado" -> VerdeActivo
        estadoConexion.startsWith("Error") -> RojoAlerta
        else -> AmbarAviso
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Encabezado con estado Bluetooth, Conectar y Salir
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Control de Estanque",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = AzulMarino
                )
                Text(
                    text = "Bluetooth ($nombreDispositivo)",
                    fontSize = 12.sp,
                    color = Color.Gray
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(colorConexion.copy(alpha = 0.12f))
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(colorConexion)
                    )
                    Text(
                        text = estadoConexion,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colorConexion
                    )
                }

                TextButton(
                    onClick = {
                        if (!tienePermisos) {
                            launcherPermisos.launch(permisosRequeridos)
                        } else {
                            intentoConexion++
                        }
                    },
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "Conectar",
                        color = AzulAgua,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                }

                TextButton(
                    onClick = onCerrarSesion,
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "Salir",
                        color = RojoAlerta,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                }
            }
        }

        // 2. Tarjeta principal con estanque visual y datos de llenado
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                Box(
                    modifier = Modifier
                        .width(95.dp)
                        .height(155.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFFE8EEF5))
                        .border(2.dp, AzulMarino.copy(alpha = 0.25f), RoundedCornerShape(16.dp)),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight(nivelAnimado)
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(colorNivel.copy(alpha = 0.75f), colorNivel)
                                )
                            )
                    )
                    Text(
                        text = "$porcentaje%",
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = if (porcentaje > 45) Color.White else AzulMarino,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "NIVEL ACTUAL",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.Gray,
                        letterSpacing = 1.sp
                    )
                    Text(
                        text = "$porcentaje%",
                        fontSize = 36.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = AzulMarino
                    )
                    Text(
                        text = "Falta $faltaPorcentaje\% (${String.format(Locale.US, "%.2f", litrosFaltantes)} L) para llenarse",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color(0xFF475569)
                    )
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = colorNivel.copy(alpha = 0.12f)
                    ) {
                        Text(
                            text = mensaje,
                            color = colorNivel,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }

        // 3. Tarjetas de estado rápido (Modo y Bomba)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            EstadoMiniCard(
                titulo = "MODO",
                valor = if (modo == "M") "Manual" else "Automático",
                colorAcento = if (modo == "M") Dorado else AzulAgua,
                modifier = Modifier.weight(1f)
            )
            EstadoMiniCard(
                titulo = "BOMBA",
                valor = if (bombaActiva == 1) "ENCENDIDA" else "APAGADA",
                colorAcento = if (bombaActiva == 1) VerdeActivo else Color.Gray,
                modifier = Modifier.weight(1f)
            )
        }

        // 4. Tarjeta de información en tiempo real
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Estado en tiempo real",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = AzulMarino
                    )
                    Text(
                        text = "${String.format(Locale.US, "%.2f", litrosActuales)} / 3.00 L",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = AzulAgua
                    )
                }

                Text(
                    text = resumenTiempoReal,
                    fontSize = 13.sp,
                    color = Color(0xFF334155),
                    lineHeight = 18.sp
                )
            }
        }

        // 5. Tarjeta de controles
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "Modo de operación",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = AzulMarino
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            modo = "A"
                            enviarComandoBluetooth("A", "Modo Automático")
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (modo == "A") AzulMarino else Color(0xFFE3E8EF),
                            contentColor = if (modo == "A") Color.White else AzulMarino
                        )
                    ) {
                        Text("Automático", fontWeight = FontWeight.SemiBold)
                    }

                    Button(
                        onClick = {
                            modo = "M"
                            enviarComandoBluetooth("M", "Modo Manual")
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (modo == "M") Dorado else Color(0xFFE3E8EF),
                            contentColor = if (modo == "M") Color.White else AzulMarino
                        )
                    ) {
                        Text("Manual", fontWeight = FontWeight.SemiBold)
                    }
                }

                HorizontalDivider(color = Color(0xFFEDF1F5))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Control de bomba",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = AzulMarino
                    )
                    if (modo != "M") {
                        Text(
                            text = "Solo en modo Manual",
                            fontSize = 12.sp,
                            color = Color.Gray
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            bombaActiva = 1
                            enviarComandoBluetooth("1", "Encender Bomba")
                        },
                        enabled = modo == "M",
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = VerdeActivo,
                            contentColor = Color.White,
                            disabledContainerColor = Color(0xFFE8ECEF),
                            disabledContentColor = Color.Gray
                        )
                    ) {
                        Text("Encender", fontWeight = FontWeight.Bold)
                    }

                    Button(
                        onClick = {
                            bombaActiva = 0
                            enviarComandoBluetooth("0", "Apagar Bomba")
                        },
                        enabled = modo == "M",
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = RojoAlerta,
                            contentColor = Color.White,
                            disabledContainerColor = Color(0xFFE8ECEF),
                            disabledContentColor = Color.Gray
                        )
                    ) {
                        Text("Apagar", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // 6. Bitácora de actividad en vivo
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF0F172A)),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Actividad en vivo",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF38BDF8)
                    )
                    TextButton(
                        onClick = { historialEventos.clear() },
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                    ) {
                        Text(
                            text = "Limpiar",
                            fontSize = 11.sp,
                            color = Color(0xFF94A3B8)
                        )
                    }
                }

                if (historialEventos.isEmpty()) {
                    Text(
                        text = "Sin eventos registrados todavía...",
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace,
                        color = Color(0xFF94A3B8)
                    )
                } else {
                    historialEventos.take(8).forEach { evento ->
                        Text(
                            text = evento,
                            fontSize = 12.sp,
                            fontFamily = FontFamily.Monospace,
                            color = Color(0xFFE2E8F0)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun EstadoMiniCard(
    titulo: String,
    valor: String,
    colorAcento: Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(