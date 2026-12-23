package com.application.bibleapp.server.plugins

import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.plugins.calllogging.CallLogging
import io.ktor.server.request.path
import org.slf4j.event.Level

fun Application.configureMonitoring() {
    install(CallLogging) {
        level = Level.INFO
        // An ESV request's path says which chapter someone opened (#377): the server passes the
        // chapter on and keeps no record of it, not even in the log.
        filter { call -> !call.request.path().startsWith("/api/v1/esv/") }
    }
}
