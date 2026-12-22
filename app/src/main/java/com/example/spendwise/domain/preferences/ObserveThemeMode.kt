package com.example.spendwise.domain.preferences

import javax.inject.Inject

class ObserveThemeMode @Inject constructor(
    private val repository: ThemePreferenceRepository
) {
    operator fun invoke() = repository.themeMode
}
