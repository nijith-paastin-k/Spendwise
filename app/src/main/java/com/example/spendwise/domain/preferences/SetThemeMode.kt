package com.example.spendwise.domain.preferences

import javax.inject.Inject

class SetThemeMode @Inject constructor(
    private val repository: ThemePreferenceRepository
) {
    suspend operator fun invoke(mode: AppearanceMode) = repository.setThemeMode(mode)
}
