package com.example.medfind

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.medfind.databinding.FragmentNearbyBinding
import com.example.lib.Institution

class NearbyFragment : Fragment() {

    private var _binding: FragmentNearbyBinding? = null
    private val binding get() = _binding!!

    private lateinit var adapter: InstitutionAdapter
    private lateinit var institutions: MutableList<Institution>

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentNearbyBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        institutions = InstitutionRepository.getInstitutions()

        adapter = InstitutionAdapter(
            institutions = institutions,
            onClick = { institution ->
                // TODO: kasneje detail fragment
            }
        )

        binding.recyclerInstitutions.layoutManager =
            LinearLayoutManager(requireContext())

        binding.recyclerInstitutions.adapter = adapter
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
