package com.example.smartclick.app.domain.connection

import com.example.smartclick.app.domain.model.RemoteCommand

class UnsupportedCommandException(
    val command: RemoteCommand,
    message: String = "Command $command is not supported by this TV controller"
) : Exception(message)
