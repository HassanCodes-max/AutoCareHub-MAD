package com.autosync.autocarehub.viewmodel

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import com.autosync.autocarehub.R
import com.autosync.autocarehub.data.model.ServiceProvider
import com.autosync.autocarehub.data.repository.ServiceProviderRepository

/** Provider directory (search + service filter), details and admin add/edit/delete/seed. */
class ProviderViewModel : BaseViewModel() {

    private val repository = ServiceProviderRepository()

    // ---------- List ----------
    private val _providers = MutableLiveData<UiState<List<ServiceProvider>>>()
    val providers: LiveData<UiState<List<ServiceProvider>>> = _providers
    private var allProviders: List<ServiceProvider> = emptyList()

    var query = ""
        private set
    var serviceFilter: String? = null
        private set

    val isFiltering get() = allProviders.isNotEmpty() && (query.isNotBlank() || serviceFilter != null)

    /** Distinct service names across all providers, used to build the filter chips. */
    val serviceCategories: List<String>
        get() = allProviders.flatMap { it.services }.map { it.trim() }.filter { it.isNotEmpty() }.distinct().sorted()

    fun loadProviders() = load(_providers, { it.isEmpty() }) {
        allProviders = repository.getProviders()
        filtered()
    }

    fun setFilters(query: String = this.query, service: String? = serviceFilter) {
        this.query = query.trim()
        serviceFilter = service
        if (_providers.value is UiState.Success || _providers.value is UiState.Empty) publishList(_providers, filtered())
    }

    private fun filtered() = allProviders.filter { provider ->
        (serviceFilter == null || provider.services.any { it.equals(serviceFilter, true) }) &&
            (query.isBlank() ||
                provider.name.contains(query, true) ||
                provider.address.contains(query, true) ||
                provider.services.any { it.contains(query, true) })
    }

    // ---------- Details / form ----------
    private val _provider = MutableLiveData<UiState<ServiceProvider?>>()
    val provider: LiveData<UiState<ServiceProvider?>> = _provider
    var formFilled = false

    fun loadProvider(providerId: String?) {
        if (providerId == null) {
            _provider.value = UiState.Success(null)
            return
        }
        load(_provider) { repository.getProvider(providerId) ?: throw NoSuchElementException() }
    }

    fun saveProvider(provider: ServiceProvider) = runAction(R.string.msg_provider_saved) {
        repository.saveProvider(provider.copy(providerId = provider.providerId.ifBlank { repository.newProviderId() }))
    }

    fun deleteProvider(provider: ServiceProvider) = runAction(R.string.msg_provider_deleted) {
        repository.deleteProvider(provider.providerId)
    }

    // ---------- Admin demo data ----------
    fun seedDemoProviders() = runAction(finish = false) {
        val added = repository.seedDemoProviders()
        showMessage(if (added > 0) R.string.msg_demo_seeded else R.string.msg_demo_already_present)
        loadProviders()
    }

    fun removeDemoProviders() = runAction(R.string.msg_demo_removed, finish = false) {
        repository.removeDemoProviders()
        loadProviders()
    }
}
