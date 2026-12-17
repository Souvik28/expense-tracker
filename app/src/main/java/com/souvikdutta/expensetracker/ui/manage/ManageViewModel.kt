package com.souvikdutta.expensetracker.ui.manage

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.souvikdutta.expensetracker.data.db.CategoryKind
import com.souvikdutta.expensetracker.domain.model.Category
import com.souvikdutta.expensetracker.domain.model.CategoryGroup
import com.souvikdutta.expensetracker.domain.model.Merchant
import com.souvikdutta.expensetracker.domain.repository.CategoryRepository
import com.souvikdutta.expensetracker.domain.repository.MerchantRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import javax.inject.Inject

data class ManageUiState(
    val groups: List<CategoryGroup> = emptyList(),
    val categories: List<Category> = emptyList(),
    val merchants: List<Merchant> = emptyList(),
    val message: String? = null,
)

/** Add, rename, move and archive categories and groups, and flag merchants as mixed (requirement 3.6, 4a.1). */
@HiltViewModel
class ManageViewModel @Inject constructor(
    private val categoryRepo: CategoryRepository,
    private val merchantRepo: MerchantRepository,
    private val clock: Clock,
) : ViewModel() {

    private val message = MutableStateFlow<String?>(null)

    val state: StateFlow<ManageUiState> = combine(
        categoryRepo.observeGroups(), categoryRepo.observeAllCategories(), merchantRepo.observeAll(), message,
    ) { groups, cats, merchants, msg -> ManageUiState(groups, cats, merchants, msg) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ManageUiState())

    fun consumeMessage() = message.update { null }

    private fun run(block: suspend () -> Unit) = viewModelScope.launch {
        try { block() } catch (e: IllegalArgumentException) { message.value = e.message } catch (e: android.database.sqlite.SQLiteConstraintException) { message.value = "That name is already in use" }
    }

    fun addGroup(name: String) = run { categoryRepo.addGroup(name) }
    fun renameGroup(id: Long, name: String) = run { categoryRepo.renameGroup(id, name) }
    fun addCategory(groupId: Long, name: String, kind: CategoryKind) = run { categoryRepo.addCategory(groupId, name, kind) }
    fun renameCategory(id: Long, name: String) = run { categoryRepo.renameCategory(id, name) }
    fun moveCategory(id: Long, groupId: Long) = run { categoryRepo.moveCategory(id, groupId) }
    fun setKind(id: Long, kind: CategoryKind) = run { categoryRepo.setKind(id, kind) }
    fun archiveCategory(id: Long, archived: Boolean) = run { categoryRepo.archiveCategory(id, archived) }
    fun setMerchantMixed(id: Long, mixed: Boolean) = run { merchantRepo.setMixed(id, mixed) }
    fun renameMerchant(id: Long, name: String) = run { merchantRepo.rename(id, name) }
    fun addMerchant(name: String, mixed: Boolean) = run {
        require(name.isNotBlank()) { "Name cannot be empty" }
        val m = merchantRepo.findOrCreate(name, clock.instant())
        if (mixed != m.isMixed) merchantRepo.setMixed(m.id, mixed)
    }
}
