package com.lepu.lepuble.activity

import androidx.appcompat.app.AppCompatActivity
import android.os.Bundle
import com.lepu.lepuble.ble.obj.LepuDevice
import com.lepu.lepuble.databinding.ActivityAboutBinding

class About : AppCompatActivity() {

    private lateinit var binding: ActivityAboutBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAboutBinding.inflate(layoutInflater)
        setContentView(binding.root)

        initUi()
    }

    @ExperimentalUnsignedTypes
    private fun initUi() {
        val i = intent
        val device = i.getParcelableExtra<LepuDevice>("er3")

        if (device != null) {
            binding.sn.text = device.sn
            binding.version.text = device.fwV
        }
    }
}