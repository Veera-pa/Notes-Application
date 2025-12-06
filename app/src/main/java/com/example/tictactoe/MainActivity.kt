package com.example.tictactoe

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.*
import androidx.compose.material3.CardDefaults.elevatedCardElevation
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.socket.client.IO
import io.socket.client.Socket
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.json.JSONObject
import androidx.compose.ui.draw.scale


class MainActivity : ComponentActivity() {
    private lateinit var socket: Socket

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        socket = IO.socket("https://tic-tac-toe-server-lgq6.onrender.com")
        setContent { TicTacToeApp(socket) }
    }
}

@Composable
fun TicTacToeApp(socket: Socket) {
    var userName by remember { mutableStateOf("") }
    var gameSelected by remember { mutableStateOf("") }
    var roomId by remember { mutableStateOf("") }
    var screenState by remember { mutableStateOf("StartScreen") }
    var mySymbol by remember { mutableStateOf("") }

    when (screenState) {
        "StartScreen" -> StartScreen(
            userName, { userName = it },
            gameSelected, { gameSelected = it },
            roomId, { roomId = it },
            onCreateRoom = {
                if (roomId.isEmpty()) roomId = "room" + (1000..9999).random()
                screenState = "WaitingScreen"
                socket.connect()
                socket.emit("joinRoom", roomId)
                socket.on("assignSymbol") { args -> mySymbol = args[0] as String }
                socket.on("startGame") { screenState = "GameScreen" }
            },
            onJoinRoom = {
                if (roomId.isNotEmpty()) {
                    screenState = "WaitingScreen"
                    socket.connect()
                    socket.emit("joinRoom", roomId)
                    socket.on("assignSymbol") { args -> mySymbol = args[0] as String }
                    socket.on("startGame") { screenState = "GameScreen" }
                }
            }
        )

        "WaitingScreen" -> WaitingForOpponentScreen(socket)
        "GameScreen" -> TicTacToeScreen(socket, userName, roomId, mySymbol)
    }
}

@Composable
fun StartScreen(
    userName: String, onNameChange: (String) -> Unit,
    gameSelected: String, onGameSelect: (String) -> Unit,
    roomId: String, onRoomIdChange: (String) -> Unit,
    onCreateRoom: () -> Unit,
    onJoinRoom: () -> Unit
) {
    val games = listOf("TicTacToe", "Sudoku")
    var expanded by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Text("🎮 Online Game Hub", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1976D2))
            Spacer(Modifier.height(20.dp))

            Text("Enter Name", fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
            Box(
                modifier = Modifier
                    .shadow(4.dp, RoundedCornerShape(10.dp))
                    .background(Color.White, RoundedCornerShape(10.dp))
                    .padding(4.dp)
            ) {
                BasicTextField(
                    value = userName,
                    onValueChange = onNameChange,
                    modifier = Modifier.padding(12.dp).width(250.dp),
                    decorationBox = { innerTextField ->
                        if (userName.isEmpty()) Text("Your Name", color = Color.Gray)
                        innerTextField()
                    }
                )
            }

            Spacer(Modifier.height(16.dp))

            Text("Select Game", fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
            Box(
                modifier = Modifier
                    .shadow(4.dp, RoundedCornerShape(10.dp))
                    .background(Color.White, RoundedCornerShape(10.dp))
                    .clickable { expanded = !expanded }
                    .padding(12.dp)
            ) {
                Text(if (gameSelected.isEmpty()) "Choose Game" else gameSelected)
                DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                    games.forEach { game ->
                        DropdownMenuItem(
                            text = { Text(game) },
                            onClick = { onGameSelect(game); expanded = false }
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            Text("Room ID", fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
            Box(
                modifier = Modifier
                    .shadow(4.dp, RoundedCornerShape(10.dp))
                    .background(Color.White, RoundedCornerShape(10.dp))
                    .padding(4.dp)
            ) {
                BasicTextField(
                    value = roomId,
                    onValueChange = onRoomIdChange,
                    modifier = Modifier.padding(12.dp).width(250.dp),
                    decorationBox = { innerTextField ->
                        if (roomId.isEmpty()) Text("Enter / Create Room ID", color = Color.Gray)
                        innerTextField()
                    }
                )
            }

            Spacer(Modifier.height(25.dp))

            Row {
                Button(
                    onClick = onCreateRoom,
                    enabled = userName.isNotEmpty() && gameSelected.isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF42A5F5)),
                    shape = RoundedCornerShape(10.dp)
                ) { Text("Create Room", color = Color.White) }

                Spacer(Modifier.width(16.dp))

                Button(
                    onClick = onJoinRoom,
                    enabled = userName.isNotEmpty() && roomId.isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF66BB6A)),
                    shape = RoundedCornerShape(10.dp)
                ) { Text("Join Room", color = Color.White) }
            }
        }
    }
}

@Composable
fun WaitingForOpponentScreen(socket: Socket) {
    var status by remember { mutableStateOf("Waiting for opponent to join...") }
    LaunchedEffect(Unit) {
        socket.on("startGame") { status = "Opponent Connected! Starting game..." }
    }
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(status, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1976D2))
    }
}

@Composable
fun TicTacToeScreen(socket: Socket, userName: String, roomId: String, mySymbol: String) {
    var board by remember { mutableStateOf(List(9) { "" }) }
    var currentPlayer by remember { mutableStateOf("X") }
    var status by remember { mutableStateOf("Waiting for opponent...") }
    var gameOver by remember { mutableStateOf(false) }
    var winnerName by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()

    fun checkWinner(): String? {
        val lines = listOf(
            listOf(0, 1, 2), listOf(3, 4, 5), listOf(6, 7, 8),
            listOf(0, 3, 6), listOf(1, 4, 7), listOf(2, 5, 8),
            listOf(0, 4, 8), listOf(2, 4, 6)
        )
        for ((a, b, c) in lines)
            if (board[a].isNotEmpty() && board[a] == board[b] && board[a] == board[c])
                return board[a]
        return if (board.all { it.isNotEmpty() }) "Draw" else null
    }

    val infiniteTransition = rememberInfiniteTransition()
    val scale by infiniteTransition.animateFloat(
        1f, 1.3f,
        animationSpec = infiniteRepeatable(tween(700), RepeatMode.Reverse)
    )

    LaunchedEffect(Unit) {
        socket.on("updateGame") { args ->
            val data = args[0] as JSONObject
            val newBoard = data.getJSONArray("board")
            val newCurrent = data.getString("currentPlayer")
            scope.launch(Dispatchers.Main) {
                board = List(9) { i -> newBoard.getString(i) }
                currentPlayer = newCurrent
                val winnerSymbol = checkWinner()
                if (winnerSymbol != null) {
                    gameOver = true
                    winnerName = when (winnerSymbol) {
                        "Draw" -> "Draw"
                        mySymbol -> userName
                        else -> "Opponent"
                    }
                    status = when (winnerName) {
                        "Draw" -> "It's a Draw!"
                        "Opponent" -> "🎉 Opponent Wins! 🎉"
                        else -> "🎉 Congratulations $winnerName Wins! 🎉"
                    }
                } else {
                    status = if (mySymbol == currentPlayer) "Your Turn" else "Opponent's Turn"
                }
            }
        }

        socket.on("gameRestarted") { args ->
            val data = args[0] as JSONObject
            val newBoard = data.getJSONArray("board")
            val newCurrent = data.getString("currentPlayer")
            scope.launch(Dispatchers.Main) {
                board = List(9) { i -> newBoard.getString(i) }
                currentPlayer = newCurrent
                gameOver = false
                winnerName = ""
                status = if (mySymbol == currentPlayer) "Your Turn" else "Opponent's Turn"
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(status, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(20.dp))

        if (!gameOver) {
            for (i in 0..2) {
                Row {
                    for (j in 0..2) {
                        val index = i * 3 + j
                        Card(
                            modifier = Modifier
                                .size(100.dp)
                                .padding(6.dp)
                                .clickable(enabled = board[index] == "" && !gameOver && mySymbol == currentPlayer) {
                                    socket.emit("makeMove", JSONObject().apply {
                                        put("roomId", roomId)
                                        put("index", index)
                                        put("player", mySymbol)
                                    })
                                },
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFFBBDEFB)),
                            elevation = elevatedCardElevation(defaultElevation = 8.dp)
                        ) {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    board[index],
                                    fontSize = 36.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (board[index] == "X") Color(0xFFD32F2F) else Color(0xFF1976D2)
                                )
                            }
                        }
                    }
                }
            }
        }

        if (gameOver) {
            Spacer(Modifier.height(20.dp))
            Text(
                if (winnerName == "Draw") "It's a Draw!" else status,
                fontSize = 26.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color(0xFFD32F2F),
                modifier = Modifier.scale(scale)
            )
            Spacer(Modifier.height(20.dp))
            Button(
                onClick = { socket.emit("restartGame", roomId) },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF42A5F5)),
                shape = RoundedCornerShape(12.dp)
            ) { Text("Restart Game", fontSize = 20.sp, color = Color.White) }
        }
    }
}
