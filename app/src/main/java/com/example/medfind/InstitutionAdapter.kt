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
    private val onClick: (Institution) -> Unit,
    private val onEdit: ((Institution) -> Unit)? = null,  // 🆕 NOVO
    private val onDelete: ((Institution) -> Unit)? = null  // 🆕 NOVO
) : RecyclerView.Adapter<InstitutionAdapter.InstitutionViewHolder>() {

    class InstitutionViewHolder(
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

            val amenityType = institution.contacts ?: institution.amenity ?: ""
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

            userLocation?.let { userLoc ->
                val institutionLoc = GeoPoint(institution.latitude, institution.longitude)
                val distance = GeoUtils.calculateDistance(userLoc, institutionLoc)
                tvDistance.text = String.format("%.1f km", distance / 1000)
                tvDistance.visibility = View.VISIBLE
            } ?: run {
                tvDistance.visibility = View.GONE
            }

            // 🆕 NOVO: Prikaži "UREJENO" badge če je bila ustanova urejena
            if (institution.isEdited) {
                chipEdited.visibility = View.VISIBLE
            } else {
                chipEdited.visibility = View.GONE
            }

            // 🆕 NOVO: Prikaži warning če manjkajo kontaktni podatki
            if (!institution.hasContactInfo()) {
                iconWarning.visibility = View.VISIBLE
                iconWarning.setColorFilter(
                    ContextCompat.getColor(holder.itemView.context, android.R.color.holo_orange_dark)
                )
            } else {
                iconWarning.visibility = View.GONE
            }
        }

        // Click listener za prikaz podrobnosti
        holder.itemView.setOnClickListener {
            onClick(institution)
        }

        // 🆕 NOVO: Long click za opcije
        holder.itemView.setOnLongClickListener {
            showOptionsDialog(holder, institution)
            true
        }
    }

    // 🆕 NOVO: Prikaži dialog z opcijami
    private fun showOptionsDialog(holder: InstitutionViewHolder, institution: Institution) {
        val context = holder.itemView.context
        val options = arrayOf(
            context.getString(R.string.edit),
            context.getString(R.string.delete)
        )

        android.app.AlertDialog.Builder(context)
            .setTitle(institution.name)
            .setItems(options) { _, which ->
                when (which) {
                    0 -> onEdit?.invoke(institution)  // Uredi
                    1 -> confirmDelete(context, institution)  // Izbriši
                }
            }
            .show()
    }

    // 🆕 NOVO: Potrdi brisanje
    private fun confirmDelete(context: android.content.Context, institution: Institution) {
        android.app.AlertDialog.Builder(context)
            .setTitle(context.getString(R.string.delete_confirmation))
            .setMessage(context.getString(R.string.delete_institution_message, institution.name))
            .setPositiveButton(context.getString(R.string.delete)) { _, _ ->
                onDelete?.invoke(institution)
            }
            .setNegativeButton(context.getString(R.string.cancel), null)
            .show()
    }

    // 🆕 NOVO: Odstrani element iz seznama
    fun removeItem(institution: Institution) {
        val position = institutions.indexOf(institution)
        if (position != -1) {
            institutions.removeAt(position)
            notifyItemRemoved(position)
        }
    }

    // 🆕 NOVO: Posodobi element v seznamu
    fun updateItem(institution: Institution) {
        val position = institutions.indexOfFirst { it.id == institution.id }
        if (position != -1) {
            institutions[position] = institution
            notifyItemChanged(position)
        }
    }
}