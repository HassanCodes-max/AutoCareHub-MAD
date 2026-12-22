package com.autosync.autocarehub.viewmodel

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import com.autosync.autocarehub.R
import com.autosync.autocarehub.data.model.AdminStats
import com.autosync.autocarehub.data.model.UserProfile
import com.autosync.autocarehub.data.model.UserRole
import com.autosync.autocarehub.data.model.Vehicle
import com.autosync.autocarehub.data.remote.FirebaseProvider
import com.autosync.autocarehub.data.repository.AdminRepository
import com.autosync.autocarehub.data.repository.UserRepository
import com.autosync.autocarehub.data.repository.VehicleRepository
import com.autosync.autocarehub.utils.AppException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

/** Admin dashboard statistics, user management and vehicle management. */
class AdminViewModel : BaseViewModel() {

    private val adminRepository = AdminRepository()
    private val userRepository = UserRepository()
    private val vehicleRepository = VehicleRepository()

    // ---------- Dashboard ----------
    private val _stats = MutableLiveData<UiState<AdminStats>>()
    val stats: LiveData<UiState<AdminStats>> = _stats

    fun loadStats() = load(_stats) { adminRepository.loadStats() }

    // ---------- Users ----------
    private val _users = MutableLiveData<UiState<List<UserProfile>>>()
    val users: LiveData<UiState<List<UserProfile>>> = _users
    private var allUsers: List<UserProfile> = emptyList()
    var userQuery = ""
        private set

    fun loadUsers() = load(_users, { it.isEmpty() }) {
        allUsers = userRepository.getAllUsers()
        filteredUsers()
    }

    fun searchUsers(text: String) {
        userQuery = text.trim()
        if (_users.value is UiState.Success || _users.value is UiState.Empty) publishList(_users, filteredUsers())
    }

    private fun filteredUsers() = allUsers.filter {
        userQuery.isBlank() || it.fullName.contains(userQuery, true) ||
            it.email.contains(userQuery, true) || it.phone.contains(userQuery)
    }

    // ---------- One user ----------
    private val _user = MutableLiveData<UiState<Pair<UserProfile, Long>>>()
    /** The user profile plus the number of vehicles they own. */
    val user: LiveData<UiState<Pair<UserProfile, Long>>> = _user
    var formFilled = false

    fun loadUser(uid: String) = load(_user) {
        // Performance: profile and vehicle count are independent reads, so they run in parallel.
        coroutineScope {
            val profile = async { userRepository.getProfile(uid) }
            val vehicleCount = async { adminRepository.countVehiclesOf(uid) }
            (profile.await() ?: throw NoSuchElementException()) to vehicleCount.await()
        }
    }

    fun updateUser(uid: String, fullName: String, phone: String, role: UserRole) =
        runAction(R.string.msg_user_updated) {
            if (uid == FirebaseProvider.auth.currentUser?.uid && role != UserRole.ADMIN) {
                throw AppException(R.string.error_cannot_demote_self)
            }
            userRepository.adminUpdateUser(uid, fullName, phone, role)
        }

    fun deleteUser(uid: String) = runAction(R.string.msg_user_deleted) {
        if (uid == FirebaseProvider.auth.currentUser?.uid) throw AppException(R.string.error_cannot_delete_self)
        adminRepository.deleteUserData(uid)
    }

    // ---------- All vehicles ----------
    private val _vehicles = MutableLiveData<UiState<List<Vehicle>>>()
    val vehicles: LiveData<UiState<List<Vehicle>>> = _vehicles
    private var allVehicles: List<Vehicle> = emptyList()
    var ownerNames: Map<String, String> = emptyMap()
        private set
    var vehicleQuery = ""
        private set

    fun loadAllVehicles() = load(_vehicles, { it.isEmpty() }) {
        // Performance: owners and vehicles are independent reads, so they run in parallel.
        coroutineScope {
            val users = async { userRepository.getAllUsers() }
            val vehicleList = async { vehicleRepository.getAllVehicles() }
            ownerNames = users.await().associate { it.uid to it.fullName }
            allVehicles = vehicleList.await()
        }
        filteredVehicles()
    }

    fun searchVehicles(text: String) {
        vehicleQuery = text.trim()
        if (_vehicles.value is UiState.Success || _vehicles.value is UiState.Empty) publishList(_vehicles, filteredVehicles())
    }

    private fun filteredVehicles() = allVehicles.filter {
        vehicleQuery.isBlank() || it.displayName.contains(vehicleQuery, true) ||
            it.registrationNumber.contains(vehicleQuery, true) ||
            ownerNames[it.userId].orEmpty().contains(vehicleQuery, true)
    }

    fun deleteVehicle(vehicle: Vehicle) = runAction(R.string.msg_vehicle_deleted, finish = false) {
        vehicleRepository.deleteVehicle(vehicle)
        loadAllVehicles()
    }
}
