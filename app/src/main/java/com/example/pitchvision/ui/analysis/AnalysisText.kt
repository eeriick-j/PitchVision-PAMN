package com.example.pitchvision.ui.analysis

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.example.pitchvision.R
import com.example.pitchvision.domain.analysis.AnalysisException
import com.example.pitchvision.domain.analysis.Engine

@Composable
fun Engine.title(): String = stringResource(
    when (this) {
        Engine.GAMESTATE -> R.string.engine_gamestate
        Engine.TOPVIEW -> R.string.engine_topview
        Engine.DEMO -> R.string.engine_demo
    },
)

@Composable
fun Engine.description(): String = stringResource(
    when (this) {
        Engine.GAMESTATE -> R.string.engine_gamestate_desc
        Engine.TOPVIEW -> R.string.engine_topview_desc
        Engine.DEMO -> R.string.engine_demo_desc
    },
)

/** User-facing text for every expected failure of the analysis flow. */
@Composable
fun AnalysisException.userMessage(): String = when (this) {
    is AnalysisException.Network -> stringResource(R.string.err_network)
    AnalysisException.UnsupportedFormat -> stringResource(R.string.err_format)
    AnalysisException.TooLarge -> stringResource(R.string.err_too_large)
    AnalysisException.NotFound -> stringResource(R.string.err_not_found)
    is AnalysisException.Server -> listOfNotNull(stringResource(R.string.err_server, code), detail).joinToString(" ")
    is AnalysisException.InvalidResponse -> stringResource(R.string.err_invalid_response)
}
