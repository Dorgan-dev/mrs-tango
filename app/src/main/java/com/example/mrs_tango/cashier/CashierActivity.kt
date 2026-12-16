package com.example.mrs_tango.cashier

import android.os.Bundle
import androidx.core.view.get
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.viewpager2.widget.ViewPager2
import com.example.mrs_tango.R
import com.example.mrs_tango.core.base.BaseDrawerActivity
import com.example.mrs_tango.databinding.ActivityCashierBinding

class CashierActivity : BaseDrawerActivity() {

    private lateinit var binding: ActivityCashierBinding

    private val navToPageIndex = mapOf(
        R.id.cashier_dashboard to 0,
        R.id.cashier_booking to 1,
        R.id.cashier_session to 2,
        R.id.cashier_transaction to 3
    )

    // Menginisialisasi view binding, drawer navigasi, serta sinkronisasi ViewPager2 dan bottom navigation.
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityCashierBinding.inflate(layoutInflater).also { setContentView(it.root) }
        initDrawer(binding.drawerLayout, binding.navigationView)
        setupViewPagerAndBottomNav()
    }

    // Menghubungkan adapter ViewPager2 dengan perubahan halaman dan pilihan item pada bottom navigation.
    private fun setupViewPagerAndBottomNav() = with(binding) {
        viewPager.adapter = CashierPagerAdapter(this@CashierActivity)

        viewPager.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) {
                super.onPageSelected(position)
                if (position in 0 until bottomNavView.menu.size()) {
                    bottomNavView.menu[position].isChecked = true
                }
            }
        })

        bottomNavView.setOnItemSelectedListener { item ->
            navToPageIndex[item.itemId]?.let { pageIndex ->
                toggleContent(useViewPager = true)
                viewPager.currentItem = pageIndex
                true
            } ?: false
        }
    }

    // Mengatur visibilitas antara ViewPager2 dan container fragment tunggal sesuai mode tampilan aktif.
    private fun toggleContent(useViewPager: Boolean) = with(binding) {
        viewPager.isVisible = useViewPager
        fragmentContainer.isVisible = !useViewPager
    }

    // Menampilkan fragment tertentu ke dalam container dan menyembunyikan ViewPager2.
    private fun replaceFragment(fragment: Fragment) {
        toggleContent(useViewPager = false)
        supportFragmentManager.beginTransaction()
            .replace(binding.fragmentContainer.id, fragment)
            .commit()
    }

    // Menangani navigasi item drawer dengan mengarahkan ke tab ViewPager2 atau mengganti fragment.
    override fun onDrawerItemSelected(itemId: Int) {
        when (itemId) {
            R.id.drawer_cashier_dashboard, R.id.nav_home -> selectBottomNav(R.id.cashier_dashboard)
            R.id.drawer_cashier_booking -> selectBottomNav(R.id.cashier_booking)
            R.id.drawer_cashier_session -> selectBottomNav(R.id.cashier_session)
            R.id.drawer_cashier_transaction -> selectBottomNav(R.id.cashier_transaction)
            // Tambahkan menu drawer tambahan (mis. Log Device / Profil / Katalog FnB) pakai replaceFragment(...)
        }
    }

    // Memilih item bottom navigation tertentu dan memastikan ViewPager2 tampil di layar.
    fun selectBottomNav(menuItemId: Int) {
        toggleContent(useViewPager = true)
        binding.bottomNavView.selectedItemId = menuItemId
    }
}