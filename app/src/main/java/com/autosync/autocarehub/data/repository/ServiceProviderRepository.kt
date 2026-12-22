package com.autosync.autocarehub.data.repository

import com.autosync.autocarehub.data.demo.DemoProviders
import com.autosync.autocarehub.data.model.ServiceProvider
import com.autosync.autocarehub.data.remote.FirebaseProvider
import kotlinx.coroutines.tasks.await

/**
 * The shared service provider directory. Every signed-in user can read it;
 * only admins can write (enforced by Firestore security rules).
 */
class ServiceProviderRepository {

    private val providers get() = FirebaseProvider.db.collection(FirebaseProvider.SERVICE_PROVIDERS)

    suspend fun getProviders(): List<ServiceProvider> =
        providers.get().await()
            .toObjects(ServiceProvider::class.java)
            .sortedBy { it.name.lowercase() }

    suspend fun getProvider(providerId: String): ServiceProvider? =
        providers.document(providerId).get().await().toObject(ServiceProvider::class.java)

    fun newProviderId(): String = providers.document().id

    suspend fun saveProvider(provider: ServiceProvider) {
        providers.document(provider.providerId).set(provider.copy(updatedAt = null)).await()
    }

    suspend fun deleteProvider(providerId: String) {
        providers.document(providerId).delete().await()
    }

    /** Admin: adds the clearly-labelled sample providers that are not present yet. */
    suspend fun seedDemoProviders(): Int {
        val existingNames = getProviders().filter { it.isDemo }.map { it.name }.toSet()
        val toAdd = DemoProviders.list().filter { it.name !in existingNames }
        if (toAdd.isEmpty()) return 0
        val batch = FirebaseProvider.db.batch()
        toAdd.forEach { sample ->
            val id = newProviderId()
            batch.set(providers.document(id), sample.copy(providerId = id))
        }
        batch.commit().await()
        return toAdd.size
    }

    /** Admin: deletes every provider marked isDemo = true. */
    suspend fun removeDemoProviders(): Int {
        val refs = providers.whereEqualTo("isDemo", true).get().await().documents.map { it.reference }
        FirebaseProvider.deleteAll(refs)
        return refs.size
    }
}
