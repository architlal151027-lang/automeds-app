package com.example.pillautomed.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.example.pillautomed.data.DashboardStats
import com.example.pillautomed.data.FrequencyType
import com.example.pillautomed.data.FoodInstruction
import com.example.pillautomed.data.Medicine
import com.example.pillautomed.data.MedicineRepository
import com.example.pillautomed.data.MedicineSchedule
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

class AppViewModel : ViewModel() {

    var medicines by mutableStateOf<List<Medicine>>(emptyList())
        private set

    var todaySchedules by mutableStateOf<List<MedicineSchedule>>(emptyList())
        private set

    var dashboardStats by mutableStateOf(
        DashboardStats(
            activeMedicines = 0,
            takenToday = 0,
            pendingToday = 0,
            completionRate = 0
        )
    )
        private set

    init {
        refreshAll()
    }

    fun addMedicine(
        name: String,
        dosageAmount: Double,
        dosageUnit: String,
        frequencyType: FrequencyType,
        intervalHours: Int?,
        times: List<LocalTime>,
        startDate: LocalDate,
        durationDays: Int?,
        foodInstruction: FoodInstruction,
        notes: String?,
        slotIndex: Int = 0
    ) {
        val medicine = Medicine(
            name = name,
            dosageAmount = dosageAmount,
            dosageUnit = dosageUnit,
            frequencyType = frequencyType,
            intervalHours = intervalHours,
            times = times,
            startDate = startDate,
            durationDays = durationDays,
            foodInstruction = foodInstruction,
            notes = notes,
            slotIndex = slotIndex.coerceIn(0, 19)
        )
        MedicineRepository.addMedicine(medicine)
        refreshAll()
    }

    fun updateMedicine(
        id: String,
        name: String,
        dosageAmount: Double,
        dosageUnit: String,
        frequencyType: FrequencyType,
        intervalHours: Int?,
        times: List<LocalTime>,
        startDate: LocalDate,
        durationDays: Int?,
        foodInstruction: FoodInstruction,
        notes: String?,
        slotIndex: Int = 0
    ) {
        val medicine = Medicine(
            id = id,
            name = name,
            dosageAmount = dosageAmount,
            dosageUnit = dosageUnit,
            frequencyType = frequencyType,
            intervalHours = intervalHours,
            times = times,
            startDate = startDate,
            durationDays = durationDays,
            foodInstruction = foodInstruction,
            notes = notes,
            slotIndex = slotIndex.coerceIn(0, 19)
        )
        MedicineRepository.updateMedicine(medicine)
        refreshAll()
    }

    fun getMedicine(id: String): Medicine? = MedicineRepository.getMedicine(id)

    fun deleteMedicine(id: String) {
        MedicineRepository.deleteMedicine(id)
        refreshAll()
    }

    fun markDoseTaken(scheduleId: String) {
        MedicineRepository.markDoseTaken(scheduleId)
        refreshAll()
    }

    fun refreshAll(now: LocalDateTime = LocalDateTime.now()) {
        MedicineRepository.refreshMissedDoses(now)
        medicines = MedicineRepository.getMedicines()
        todaySchedules = MedicineRepository.getTodaySchedules(now.toLocalDate())
        dashboardStats = MedicineRepository.getDashboardStats(now.toLocalDate())
    }

    fun getNextDose(now: LocalDateTime = LocalDateTime.now()): MedicineSchedule? {
        return MedicineRepository.getNextDose(now)
    }

    /** Returns the slot index for the first dose currently due (for BLE ROTATE command). Sorted: BEFORE_FOOD first, then by time. */
    fun getDueSlotForRotation(now: LocalDateTime = LocalDateTime.now()): Int? {
        return MedicineRepository.getDueSlotForRotation(now)
    }

    fun getHistory(from: LocalDate, to: LocalDate): List<MedicineSchedule> {
        return MedicineRepository.getHistory(from, to)
    }
}

