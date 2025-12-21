package com.example.medfind

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.example.lib.Institution
import com.example.medfind.databinding.FragmentEditInstitutionBinding

class EditInstitutionFragment : Fragment() {

    private var _binding: FragmentEditInstitutionBinding? = null
    private val binding get() = _binding!!

    private lateinit var repository: EditedInstitutionsRepository
    private var institution: Institution? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Preberemo objekt iz Bundle s key institution
        institution = arguments?.getSerializable("institution", Institution::class.java)
    }

    // ker uporablamo ViewBinding moramo overrirdati
    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentEditInstitutionBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        repository = EditedInstitutionsRepository(requireContext()) // Ustvarimo repositori

        // Če je institucija na voljo, napolni UI in nastavi listenerje
        institution?.let { inst ->
            existingData(inst)
            setupClickListeners(inst)
        } ?: run {
            Toast.makeText(requireContext(), "Error loading institution", Toast.LENGTH_SHORT).show()
            findNavController().navigateUp()
        }
    }

    //
    private fun existingData(inst: Institution) {
        binding.apply {
            tvInstitutionName.text = inst.name
            tvInstitutionAddress.text = inst.address

            // Obstoječi podatki
            etPhone.setText(inst.getPrimaryPhone() ?: "")
            etEmail.setText(inst.email ?: "")
            etWebsite.setText(inst.website ?: "")
            etOpeningHours.setText(inst.openingHours ?: "")
        }
    }

    private fun setupClickListeners(inst: Institution) {
        binding.apply {
            btnBack.setOnClickListener {
                findNavController().navigateUp()
            }

            btnSave.setOnClickListener {
                saveChanges(inst)
            }
        }
    }

    private fun saveChanges(inst: Institution) {
        val phone = binding.etPhone.text.toString().trim()
        val email = binding.etEmail.text.toString().trim()
        val website = binding.etWebsite.text.toString().trim()
        val openingHours = binding.etOpeningHours.text.toString().trim()

        if (email.isNotEmpty() && !android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            binding.etEmail.error = getString(R.string.invalid_email)
            return
        }

        // Posodobljeno copijo objekta
        val updatedInstitution = inst.copy(
            phones = if (phone.isNotEmpty()) listOf(phone) else inst.phones,
            email = email.ifEmpty { inst.email },
            website = website.ifEmpty { inst.website },
            openingHours = openingHours.ifEmpty { inst.openingHours },
            isEdited = true
        )

        repository.saveEditedInstitution(updatedInstitution)

        Toast.makeText(
            requireContext(),
            getString(R.string.changes_saved),
            Toast.LENGTH_SHORT
        ).show()

        findNavController().navigateUp()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}