package com.example.a3d_model_viewer

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import org.json.JSONArray
import org.json.JSONObject

data class AvailableModel(
    val assetName: String,
    val displayName: String,
    val categories: List<String>
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val _modelInstances = MutableStateFlow<List<ModelInstance>>(emptyList())
    val modelInstances: StateFlow<List<ModelInstance>> = _modelInstances.asStateFlow()

    private var nextId = 0
    private val sharedPrefs = application.getSharedPreferences("3d_model_viewer_prefs", Context.MODE_PRIVATE)

    // Dynamic, reactive list of available models (starts with built-in asset catalog)
    private val _availableModels = MutableStateFlow<List<AvailableModel>>(emptyList())
    val availableModels: StateFlow<List<AvailableModel>> = _availableModels.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedCategory = MutableStateFlow("All")
    val selectedCategory: StateFlow<String> = _selectedCategory.asStateFlow()

    private val _canvasScale = MutableStateFlow(1.0f)
    val canvasScale: StateFlow<Float> = _canvasScale.asStateFlow()

    private val _isScrollLocked = MutableStateFlow(false)
    val isScrollLocked: StateFlow<Boolean> = _isScrollLocked.asStateFlow()

    val filteredAvailableModels: StateFlow<List<AvailableModel>> = combine(
        _availableModels,
        _searchQuery,
        _selectedCategory
    ) { models, query, category ->
        models.filter { model ->
            val matchesCategory = category == "All" || model.categories.contains(category)
            val matchesQuery = query.isEmpty() || model.displayName.contains(query, ignoreCase = true)
            matchesCategory && matchesQuery
        }
    }.stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    init {
        // 1. Restore Custom Catalog Assets
        val savedCatalog = sharedPrefs.getString("saved_catalog", "")
        _availableModels.value = deserializeAvailableModels(savedCatalog)

        // 2. Restore Active Spawned Models
        val savedInstances = sharedPrefs.getString("saved_models", "")
        if (!savedInstances.isNullOrEmpty()) {
            val restored = deserializeInstances(savedInstances)
            _modelInstances.value = restored
            nextId = restored.maxOfOrNull { it.id }?.let { it + 1 } ?: 0
        }
    }

    private fun getDefaultAvailableModels(): List<AvailableModel> {
        return listOf(
            AvailableModel("rocket_bike.glb", "Rocket Bike", listOf("Premium", "Vehicles")),
            AvailableModel("datsun.glb", "Datsun 240Z", listOf("Premium", "Vehicles")),
            AvailableModel("Duck.glb", "Rubber Duck", listOf("Free")),
            AvailableModel("ship_in_a_bottle.glb", "Ship in a Bottle", listOf("Premium", "Architecture")),
            AvailableModel("DamagedHelmet.glb", "Sci-Fi Helmet", listOf("Premium", "Architecture")),
            AvailableModel("Avocado.glb", "Avocado", listOf("Free")),
            AvailableModel("Box.glb", "Standard Box", listOf("Free", "Architecture"))
        )
    }

    private fun persistInstances(instances: List<ModelInstance>) {
        try {
            val jsonArray = JSONArray()
            for (model in instances) {
                val jsonObj = JSONObject().apply {
                    put("id", model.id)
                    put("assetName", model.assetName)
                    put("x", model.x.toDouble())
                    put("y", model.y.toDouble())
                    put("width", model.width.toDouble())
                    put("height", model.height.toDouble())
                    put("isInteractMode", model.isInteractMode)
                }
                jsonArray.put(jsonObj)
            }
            sharedPrefs.edit().putString("saved_models", jsonArray.toString()).apply()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun deserializeInstances(jsonStr: String): List<ModelInstance> {
        val list = mutableListOf<ModelInstance>()
        try {
            val jsonArray = JSONArray(jsonStr)
            for (i in 0 until jsonArray.length()) {
                val jsonObj = jsonArray.getJSONObject(i)
                val model = ModelInstance(
                    id = jsonObj.getInt("id"),
                    assetName = jsonObj.getString("assetName"),
                    x = jsonObj.optDouble("x", 50.0).toFloat(),
                    y = jsonObj.optDouble("y", 50.0).toFloat(),
                    width = jsonObj.optDouble("width", 350.0).toFloat(),
                    height = jsonObj.optDouble("height", 350.0).toFloat(),
                    isInteractMode = jsonObj.optBoolean("isInteractMode", false)
                )
                list.add(model)
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return list
    }

    private fun persistCatalog(catalog: List<AvailableModel>) {
        try {
            val jsonArray = JSONArray()
            for (model in catalog) {
                val jsonObj = JSONObject().apply {
                    put("assetName", model.assetName)
                    put("displayName", model.displayName)
                    put("categories", JSONArray(model.categories))
                }
                jsonArray.put(jsonObj)
            }
            sharedPrefs.edit().putString("saved_catalog", jsonArray.toString()).apply()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun deserializeAvailableModels(jsonStr: String?): List<AvailableModel> {
        if (jsonStr.isNullOrEmpty()) return getDefaultAvailableModels()
        val list = mutableListOf<AvailableModel>()
        try {
            val jsonArray = JSONArray(jsonStr)
            for (i in 0 until jsonArray.length()) {
                val jsonObj = jsonArray.getJSONObject(i)
                val categoriesArray = jsonObj.getJSONArray("categories")
                val categoriesList = mutableListOf<String>()
                for (j in 0 until categoriesArray.length()) {
                    categoriesList.add(categoriesArray.getString(j))
                }
                list.add(
                    AvailableModel(
                        assetName = jsonObj.getString("assetName"),
                        displayName = jsonObj.getString("displayName"),
                        categories = categoriesList
                    )
                )
            }
        } catch (e: Exception) {
            e.printStackTrace()
            return getDefaultAvailableModels()
        }
        return list
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setSelectedCategory(category: String) {
        _selectedCategory.value = category
    }

    fun setCanvasScale(scale: Float) {
        _canvasScale.value = scale
    }

    fun setScrollLocked(locked: Boolean) {
        _isScrollLocked.value = locked
    }

    fun addModel(modelName: String, density: Float) {
        val lastModel = _modelInstances.value.lastOrNull()
        val newY = lastModel?.let { it.y + (it.height * density) + (20f * density) } ?: (50f * density)
        
        val newModel = ModelInstance(
            id = nextId++,
            assetName = modelName,
            x = 50f * density,
            y = newY,
            width = 350f,
            height = 350f
        )
        val updated = _modelInstances.value + newModel
        _modelInstances.value = updated
        persistInstances(updated)
    }

    fun addCustomLocalModel(uriString: String, displayName: String, density: Float) {
        // 1. Instantly spawn the model in the 3D viewport canvas
        val lastModel = _modelInstances.value.lastOrNull()
        val newY = lastModel?.let { it.y + (it.height * density) + (20f * density) } ?: (50f * density)
        
        val newModel = ModelInstance(
            id = nextId++,
            assetName = uriString,
            x = 50f * density,
            y = newY,
            width = 350f,
            height = 350f
        )
        val updated = _modelInstances.value + newModel
        _modelInstances.value = updated
        persistInstances(updated)

        // 2. Register the model in the available models catalog flow if not already present
        val alreadyExists = _availableModels.value.any { it.assetName == uriString }
        if (!alreadyExists) {
            val localModel = AvailableModel(
                assetName = uriString,
                displayName = displayName,
                categories = listOf("Local")
            )
            val updatedCatalog = _availableModels.value + localModel
            _availableModels.value = updatedCatalog
            persistCatalog(updatedCatalog)
        }
    }

    fun updateModel(updatedModel: ModelInstance) {
        val updated = _modelInstances.value.map { model ->
            if (model.id == updatedModel.id) updatedModel else model
        }
        _modelInstances.value = updated
        persistInstances(updated)
    }

    fun removeModel(modelId: Int) {
        val updated = _modelInstances.value.filter { it.id != modelId }
        _modelInstances.value = updated
        persistInstances(updated)
    }
}
