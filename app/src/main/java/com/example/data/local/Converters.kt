package com.example.data.local

import androidx.room.TypeConverter

class Converters {
    @TypeConverter
    fun fromTicketStatus(status: TicketStatus): String = status.name

    @TypeConverter
    fun toTicketStatus(value: String): TicketStatus = TicketStatus.fromString(value)
}
