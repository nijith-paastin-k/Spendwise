package com.example.finvault.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.finvault.R
import com.example.finvault.presentation.utils.AppLog
import com.example.finvault.domain.model.VaultDocument
import com.example.finvault.domain.model.VaultDocumentRepository
import com.example.finvault.presentation.utils.AppToast
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.IOException
import java.security.GeneralSecurityException
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class DocumentVaultViewModel @Inject constructor(
    private val vaultDocumentRepository: VaultDocumentRepository,
) : ViewModel() {

    val documents: StateFlow<List<VaultDocument>> = vaultDocumentRepository.documents
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000L),
            initialValue = emptyList(),
        )

    fun saveDocument(document: VaultDocument) {
        viewModelScope.launch {
            try {
                vaultDocumentRepository.saveDocument(document)
                AppToast.showSuccess(messageRes = R.string.vault_saved_success)
            } catch (exception: IOException) {
                AppLog.e(TAG, "saveDocument :: Failed saving document", exception)
                AppToast.showError(messageRes = R.string.vault_save_error)
            } catch (exception: GeneralSecurityException) {
                AppLog.e(TAG, "saveDocument :: Encryption failed", exception)
                AppToast.showError(messageRes = R.string.vault_save_error)
            }
        }
    }

    fun deleteDocument(documentId: String) {
        viewModelScope.launch {
            try {
                vaultDocumentRepository.deleteDocument(documentId)
                AppToast.showSuccess(messageRes = R.string.vault_deleted_success)
            } catch (exception: IOException) {
                AppLog.e(TAG, "deleteDocument :: Failed deleting document", exception)
                AppToast.showError(messageRes = R.string.vault_delete_error)
            }
        }
    }

    companion object {
        private const val TAG = "VAULT VIEWMODEL"
    }
}
