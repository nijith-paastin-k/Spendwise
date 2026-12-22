package com.example.spendwise.data.preferences

import com.example.spendwise.core.logging.AppLog
import com.example.spendwise.domain.preferences.ExchangeRateRepository
import com.example.spendwise.domain.preferences.ExchangeRateSnapshot
import com.example.spendwise.domain.preferences.SupportedCurrency
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

@Singleton
class OpenExchangeRateRepository @Inject constructor() : ExchangeRateRepository {
    override suspend fun fetchLatestRates(
        baseCurrency: SupportedCurrency,
    ): Result<ExchangeRateSnapshot> = withContext(Dispatchers.IO) {
        val endpoint = "$BASE_URL/${baseCurrency.code}"
        val connection = try {
            (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                setRequestProperty("Accept", "application/json")
            }
        } catch (exception: IOException) {
            AppLog.e(TAG, "fetchLatestRates :: Failed to open connection", exception)
            return@withContext Result.failure(exception)
        }

        try {
            if (connection.responseCode !in 200..299) {
                val error = IOException("Exchange rate service returned HTTP ${connection.responseCode}")
                AppLog.e(TAG, "fetchLatestRates :: Request failed with status=${connection.responseCode}")
                return@withContext Result.failure(error)
            }
            val body = connection.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(body)
            val result = json.optString("result")
            if (!result.equals("success", ignoreCase = true)) {
                val errorType = json.optString("error-type").ifBlank { "unknown" }
                return@withContext Result.failure(IOException("Exchange rate error: $errorType"))
            }
            val ratesJson = json.optJSONObject("rates")
                ?: return@withContext Result.failure(IOException("Exchange rate response missing rates"))

            val parsedRates = buildMap {
                val keys = ratesJson.keys()
                while (keys.hasNext()) {
                    val code = keys.next().uppercase()
                    val value = ratesJson.optDouble(code, Double.NaN)
                    if (value.isFinite() && value > 0.0) {
                        put(code, value)
                    }
                }
            }
            if (parsedRates.isEmpty()) {
                return@withContext Result.failure(IOException("Exchange rate response contained no usable rates"))
            }

            val updatedSeconds = json.optLong("time_last_update_unix", 0L)
            val updatedAtMillis = if (updatedSeconds > 0L) {
                updatedSeconds * 1000L
            } else {
                System.currentTimeMillis()
            }

            Result.success(
                ExchangeRateSnapshot(
                    baseCurrency = baseCurrency,
                    rates = parsedRates,
                    updatedAtMillis = updatedAtMillis,
                )
            )
        } catch (exception: Exception) {
            AppLog.e(TAG, "fetchLatestRates :: Failed to parse exchange rates", exception)
            Result.failure(exception)
        } finally {
            connection.disconnect()
        }
    }

    private companion object {
        const val TAG = "EXCHANGE RATES"
        const val BASE_URL = "https://open.er-api.com/v6/latest"
        const val TIMEOUT_MS = 12_000
    }
}
