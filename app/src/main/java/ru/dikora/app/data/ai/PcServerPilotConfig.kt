package ru.dikora.app.data.ai

/** Closed, independently installed acceptance app only. Stable public directory and public
 * verification key are from ordinary R59Route.java blob 26b598fa4de966da7aa80624b99a6a28aa36f08f.
 * No server credential or mutable tunnel address is embedded. */
private const val PC_DIRECTORY = "https://ntfy.sh/dv59-3ca3572ab038ee2bb331ebbdc2d32a98da1ced84/json?poll=1&since=latest"
private const val PC_DIRECTORY_AUTHORITY = "ntfy.sh"
private const val PC_ROUTE_PUBLIC_KEY = "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAEMh/6VMAWGeWqW1GO6A88chSzqd07s3OZfoBSsJ5xJTgJKgQfiThJO6BJ60+4I74HSh9/bdSJxl9TRwoua43wNA=="
private const val PC_ROUTE_SUFFIX = "app.lhr.life"

internal fun approvedPcServerPilotConfig(applicationId:String, debug:Boolean): PcHttpsRouteConfig? =
    if(debug && applicationId=="ru.dikora.app.acceptancepilot")
        PcHttpsRouteConfig(PC_DIRECTORY,PC_DIRECTORY_AUTHORITY,PC_ROUTE_SUFFIX,PC_ROUTE_PUBLIC_KEY)
    else null

/** Construction is lazy: no network or device key access until explicit PC disclosure and send. */
internal fun createPcServerPilotTransport(applicationId:String,debug:Boolean): AiPcServerTransport? =
    approvedPcServerPilotConfig(applicationId,debug)?.let { AiPcHttpsTransport(it) }
