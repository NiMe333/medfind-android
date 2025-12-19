package com.example.medfind

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.example.lib.Institution
import com.example.medfind.databinding.ItemInstitutionBinding

class InstitutionAdapter(
    private val institutions: MutableList<Institution>,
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
            tvRating.text = "⭐ ${institution.getAverageRating()}"
        }

        holder.itemView.setOnClickListener {
            onClick(institution)
        }
    }
}
