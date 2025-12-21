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
        institution = arguments?.getSerializable("institution") as? Institution
    }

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

        repository = EditedInstitutionsRepository(requireContext())

        institution?.let { inst ->
            populateFields(inst)
            setupClickListeners(inst)
        } ?: run {
            Toast.makeText(requireContext(), "Napaka pri nalaganju ustanove", Toast.LENGTH_SHORT).show()
            findNavController().navigateUp()
        }
    }

    private fun populateFields(inst: Institution) {
        binding.apply {
            tvInstitutionName.text = inst.name
            tvInstitutionAddress.text = inst.address

            // Obstoječi podatki
            etPhone.setText(inst.getPrimaryPhone() ?: "")
            etEmail.setText(inst.email ?: "")
            etWebsite.setText(inst.website ?: "")
            etOpeningHours.setText(inst.openingHours ?: "")
            etDescription.setText(inst.description ?: "")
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
        val description = binding.etDescription.text.toString().trim()

        // Validacija email-a
        if (email.isNotEmpty() && !android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            binding.etEmail.error = getString(R.string.invalid_email)
            return
        }

        // Ustvari posodobljeno ustanovo
        val updatedInstitution = inst.copy(
            phones = if (phone.isNotEmpty()) listOf(phone) else inst.phones,
            email = email.ifEmpty { inst.email },
            website = website.ifEmpty { inst.website },
            openingHours = openingHours.ifEmpty { inst.openingHours },
            description = description.ifEmpty { inst.description },
            isEdited = true
        )

        // Shrani spremembe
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