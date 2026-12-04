package data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ZoneListDto(
    val success: Boolean,
    val result: List<ZoneDto> = emptyList(),
    @SerialName("result_info")
    val resultInfo: ResultInfoDto? = null,
    val errors: List<CloudflareErrorDto> = emptyList(),
)
