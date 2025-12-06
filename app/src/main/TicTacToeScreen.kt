package com.example.tictactoe

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.socket.client.Socket
import io.socket.emitter.Emitter
import org.json.JSONObject

@Composable
fun TicTacToeScreen() {
    val socket: Socket? = SocketManager.getSocket()

    var playerName by remember { mutableStateOf("") }
    var gameSelected by remember { mutableStateOf("") }
    var board by remember { mutableStateOf(List(9) { "" }) }
    var currentPlayer by remember { mutableStateOf("X") }
    var statusText by remember { mutableStateOf("Enter your name and select game") }
    var gameStarted by remember { mutableStateOf(false) }
    var winner by remember { mutableStateOf("") }

    val games = listOf("TicTacToe", "AnotherGame")
    var expanded by remember { mutableStateOf(false) }

    // Join room when name & TicTacToe selected
    LaunchedEffect(playerName, gameSelected) {
        if (!socket.isNullOrEmpty() && playerName.isNotEmpty() && gameSelected == "TicTacToe") {
            val joinData = JSONObject().apply {
                put("roomId", "room1")
                put("playerName", playerName)
            }
            socket?.emit("joinRoom", joinData)
            statusText = "Waiting for another player..."
        }
    }

    // Socket listeners
    DisposableEffect(socket) {
        if (socket != null) {
            val startGameListener = Emitter.Listener {
                gameStarted = true
                statusText = "Game started! Your turn."
            }

            val updateGameListener = Emitter.Listener { args ->
                if (args.isNotEmpty()) {
                    val roomData = args[0] as JSONObject
                    val jsonArray = roomData.getJSONArray("board")
                    val newBoard = MutableList(9) { "" }
                    for (i in 0 until jsonArray.length()) {
                        newBoard[i] = jsonArray.optString(i, "")
                    }
                    board = newBoard
                    currentPlayer = roomData.optString("currentPlayer", "X")
                    winner = roomData.optString("winner", "")
                    if (winner.isNotEmpty()) {
                        statusText = if (winner == playerName) "You won!" else "$winner won!"
                    }
                }
            }

            socket.on("startGame", startGameListener)
            socket.on("updateGame", updateGameListener)

            onDispose {
                socket.off("startGame", startGameListener)
                socket.off("updateGame", updateGameListener)
            }
        }
        onDispose { }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF121212))
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {

        if (!gameStarted) {
            // Name input
            OutlinedTextField(
                value = playerName,
                onValueChange = { playerName = it },
                label = { Text("Enter Name") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                modifier = Modifier.fillMaxWidth(0.8f)
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Game selection dropdown
            Box {
                OutlinedTextField(
                    value = gameSelected,
                    onValueChange = {},
                    label = { Text("Select Game") },
                    readOnly = true,
                    modifier = Modifier
                        .fillMaxWidth(0.8f)
                        .clickable { expanded = true }
                )

                DropdownMenu(
                    expanded = expanded,
                    onDismissRequest = { expanded = false }
                ) {
                    games.forEach { game ->
                        DropdownMenuItem(
                            text = { Text(game) }, // Correct usage
                            onClick = {
                                gameSelected = game
                                expanded = false
                            }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            Text(text = statusText, color = Color.White, fontSize = 18.sp)

        } else {
            // Game board
            Text(
                text = statusText,
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(20.dp))

            Column {
                for (i in 0..2) {
                    Row {
                        for (j in 0..2) {
                            val index = i * 3 + j
                            Box(
                                modifier = Modifier
                                    .size(100.dp)
                                    .background(Color.Gray)
                                    .clickable(enabled = board[index].isEmpty() && winner.isEmpty()) {
                                        val moveData = JSONObject().apply {
                                            put("roomId", "room1")
                                            put("index", index)
                                            put("playerName", playerName)
                                        }
                                        socket?.emit("makeMove", moveData)
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(text = board[index], color = Color.White, fontSize = 40.sp)
                            }
                        }
                    }
                }
            }

            if (winner.isNotEmpty()) {
                Spacer(modifier = Modifier.height(20.dp))
                Button(onClick = {
                    val resetData = JSONObject().apply { put("roomId", "room1") }
                    socket?.emit("resetGame", resetData)
                    winner = ""
                    board = List(9) { "" }
                    statusText = "Waiting for another player..."
                }) {
                    Text("Play Again")
                }
            }
        }
    }
}

// Helper for null-safety
fun Socket?.isNullOrEmpty(): Boolean = this != null && this.connected()
