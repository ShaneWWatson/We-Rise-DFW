package com.riseup.werisedfw.ui

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.riseup.werisedfw.R
import com.riseup.werisedfw.data.Service
import com.riseup.werisedfw.databinding.ItemServiceBinding
import com.riseup.werisedfw.util.HoursParser
import com.riseup.werisedfw.util.OpenStatus
import com.riseup.werisedfw.util.ServiceWithDistance

/**
 * Renders a list of [ServiceWithDistance] items as cards. Each card shows the
 * open/closed/unknown dot, name, faith-based badge, address, distance, and a
 * short blurb. Tapping a card opens the detail screen via [onClick].
 */
class ServiceListAdapter(
    private val onClick: (Service) -> Unit,
) : ListAdapter<ServiceWithDistance, ServiceListAdapter.ViewHolder>(DiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemServiceBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false,
        )
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val item = getItem(position)
        holder.bind(item.service, item.distanceMiles, onClick)
    }

    /** Identity and content comparison for [DiffUtil] change animation. */
    private class DiffCallback : DiffUtil.ItemCallback<ServiceWithDistance>() {
        override fun areItemsTheSame(
            oldItem: ServiceWithDistance,
            newItem: ServiceWithDistance,
        ): Boolean = oldItem.service.id == newItem.service.id

        override fun areContentsTheSame(
            oldItem: ServiceWithDistance,
            newItem: ServiceWithDistance,
        ): Boolean = oldItem == newItem
    }

    /** Per-card view holder backed by [ItemServiceBinding]. */
    class ViewHolder(private val binding: ItemServiceBinding) : RecyclerView.ViewHolder(binding.root) {

        /**
         * Populates this card with [service] data and distance.
         */
        fun bind(service: Service, miles: Double, onClick: (Service) -> Unit) {
            binding.serviceName.text = service.name
            binding.serviceAddress.text = service.address
            binding.serviceBlurb.text = service.blurb
            binding.faithBadge.visibility = if (service.faithBased) View.VISIBLE else View.GONE

            val status = HoursParser.statusAt(service.hours)
            val (iconRes, labelRes) = when (status) {
                OpenStatus.OPEN -> R.drawable.ic_dot_open to R.string.open_now
                OpenStatus.CLOSED -> R.drawable.ic_dot_closed to R.string.closed
                OpenStatus.UNKNOWN -> R.drawable.ic_dot_unknown to R.string.hours_unknown
            }
            binding.statusDot.setImageResource(iconRes)

            val context = binding.root.context
            val statusWord = context.getString(labelRes)
            binding.serviceMeta.text = context.getString(R.string.service_meta_format, miles, statusWord)

            binding.root.setOnClickListener { onClick(service) }
        }
    }
}
