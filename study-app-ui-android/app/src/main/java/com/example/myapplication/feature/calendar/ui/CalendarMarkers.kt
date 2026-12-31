package com.example.myapplication.feature.calendar.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable

@Composable
internal fun studyMarker() = MaterialTheme.colorScheme.primary

@Composable
internal fun reviewMarker() = MaterialTheme.colorScheme.onSurface

@Composable
internal fun scheduledMarker() = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
