package dev.denison.applianceloop.ui

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.TextView
import dev.denison.applianceloop.R
import dev.denison.applianceloop.model.Appliance
import dev.denison.applianceloop.model.WarrantyStatus
import dev.denison.applianceloop.model.calculateWarrantyStatus
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

class ApplianceAdapter(
    private val context: Context,
    private var records: List<Appliance> = emptyList(),
    private var today: LocalDate = LocalDate.now(ZoneOffset.UTC)
) : BaseAdapter() {

    override fun getCount(): Int = records.size

    override fun getItem(position: Int): Appliance = records[position]

    override fun getItemId(position: Int): Long = records[position].id

    override fun hasStableIds(): Boolean = true

    fun update(newRecords: List<Appliance>, newToday: LocalDate) {
        records = newRecords
        today = newToday
        notifyDataSetChanged()
    }

    override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
        val row = convertView ?: LayoutInflater.from(context)
            .inflate(R.layout.row_appliance, parent, false)

        val appliance = getItem(position)
        val expiry = Instant.ofEpochMilli(appliance.expiryDate)
            .atZone(ZoneOffset.UTC)
            .toLocalDate()
        val status = calculateWarrantyStatus(today, expiry)

        val nameView = row.findViewById<TextView>(R.id.rowApplianceName)
        val expiryView = row.findViewById<TextView>(R.id.rowExpiryDate)
        val statusView = row.findViewById<TextView>(R.id.rowWarrantyStatus)
        val billView = row.findViewById<TextView>(R.id.rowBillAvailability)

        nameView.text = appliance.name
        expiryView.text = "Warranty expires ${expiry.format(readableDateFormatter)}"

        val statusText = when (status) {
            WarrantyStatus.EXPIRED -> context.getString(R.string.status_expired)
            WarrantyStatus.EXPIRING_SOON -> context.getString(R.string.status_expiring_soon)
            WarrantyStatus.ACTIVE -> context.getString(R.string.status_active)
        }
        statusView.text = statusText

        billView.text = if (appliance.billPath.isNullOrBlank()) {
            context.getString(R.string.bill_not_attached)
        } else {
            context.getString(R.string.bill_attached)
        }

        row.isClickable = true
        row.isFocusable = true
        row.tag = appliance.id
        row.contentDescription = "${appliance.name}. $statusText. Warranty expires ${expiry.format(readableDateFormatter)}. " +
            if (appliance.billPath.isNullOrBlank()) {
                context.getString(R.string.bill_not_attached)
            } else {
                context.getString(R.string.bill_attached)
            }

        return row
    }

    companion object {
        private val readableDateFormatter: DateTimeFormatter =
            DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
    }
}
