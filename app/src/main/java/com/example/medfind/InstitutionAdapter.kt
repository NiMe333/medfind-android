package com.example.medfind

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.example.lib.Institution
import com.example.medfind.databinding.ItemInstitutionBinding
import org.osmdroid.util.GeoPoint

class InstitutionAdapter(
    private val institutions: MutableList<Institution>,
    private val userLocation: GeoPoint? = null,
    private val onClick: (Institution) -> Unit
) : RecyclerView.Adapter<InstitutionAdapter.InstitutionViewHolder>() {

    inner class InstitutionViewHolder(
        val binding: ItemInstitutionBinding
    ) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): InstitutionViewHolder {
        val binding = ItemInstitutionBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return InstitutionViewHolder(binding)
    }

    override fun getItemCount(): Int = institutions.size

    override fun onBindViewHolder(holder: InstitutionViewHolder, position: Int) {
        val institution = institutions[position]

        holder.binding.apply {
            tvName.text = institution.name
            tvAddress.text = institution.address

            // Postavi tip ustanove
            val amenityType = institution.contacts ?: ""
            when (amenityType) {
                "hospital" -> {
                    chipType.text = "BOLNIŠNICA"
                    ivInstitutionIcon.setImageResource(R.drawable.ic_hospital)
                    ivInstitutionIcon.setColorFilter(
                        ContextCompat.getColor(holder.itemView.context, android.R.color.holo_red_dark)
                    )
                }
                "pharmacy" -> {
                    chipType.text = "LEKARNA"
                    ivInstitutionIcon.setImageResource(R.drawable.ic_pharmacy)
                    ivInstitutionIcon.setColorFilter(
                        ContextCompat.getColor(holder.itemView.context, android.R.color.holo_green_dark)
                    )
                }
                "clinic" -> {
                    chipType.text = "AMBULANTA"
                    ivInstitutionIcon.setImageResource(android.R.drawable.ic_menu_mylocation)
                    ivInstitutionIcon.setColorFilter(
                        ContextCompat.getColor(holder.itemView.context, android.R.color.holo_blue_dark)
                    )
                }
                else -> {
                    chipType.text = "USTANOVA"
                    ivInstitutionIcon.setImageResource(android.R.drawable.ic_menu_mylocation)
                }
            }

            // Izračunaj in prikaži razdaljo
            userLocation?.let { userLoc ->
                val institutionLoc = GeoPoint(institution.latitude, institution.longitude)
                val distance = GeoUtils.calculateDistance(userLoc, institutionLoc)
                tvDistance.text = String.format("%.1f km", distance / 1000)
                tvDistance.visibility = View.VISIBLE
            } ?: run {
                tvDistance.visibility = View.GONE
            }
        }

        holder.itemView.setOnClickListener {
            onClick(institution)
        }
    }
}