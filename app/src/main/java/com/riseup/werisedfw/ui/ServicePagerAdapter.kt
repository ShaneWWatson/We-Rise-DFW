package com.riseup.werisedfw.ui

import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentActivity
import androidx.viewpager2.adapter.FragmentStateAdapter
import com.riseup.werisedfw.data.Category

/**
 * Backs the bottom-half [androidx.viewpager2.widget.ViewPager2] with one
 * [ServiceListFragment] per category. Fragments observe [MainViewModel] directly
 * so lazily created or restored tabs never lose results.
 */
class ServicePagerAdapter(activity: FragmentActivity) : FragmentStateAdapter(activity) {

    override fun getItemCount(): Int = TAB_ORDER.size

    override fun createFragment(position: Int): Fragment =
        ServiceListFragment.newInstance(categoryForPosition(position))

    /** Maps a tab [position] (0 = Food, 1 = Clothing, 2 = Shelter) to its [Category]. */
    fun categoryForPosition(position: Int): Category =
        TAB_ORDER.getOrElse(position) { Category.SHELTER }

    private companion object {
        /** Fixed order of categories matching the tab positions 0, 1, 2. */
        val TAB_ORDER = listOf(Category.FOOD, Category.CLOTHING, Category.SHELTER)
    }
}
