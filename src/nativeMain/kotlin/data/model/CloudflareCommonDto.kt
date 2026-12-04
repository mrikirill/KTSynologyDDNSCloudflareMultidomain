package data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class CloudflareErrorDto(
    val code: Int,
    val message: String,
)

@Serializable
data class ResultInfoDto(
    val page: Int = 1,
    @SerialName("per_page")
    val perPage: Int = 50,
    val count: Int = 0,
    @SerialName("total_count")
    val totalCount: Int = 0,
    @SerialName("total_pages")
    val totalPages: Int = 1,
)
