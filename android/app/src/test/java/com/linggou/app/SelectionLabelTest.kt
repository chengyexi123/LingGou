package com.linggou.app

import com.linggou.app.feature.themes.durationLabel
import org.junit.Assert.assertEquals
import org.junit.Test

class SelectionLabelTest {
    @Test fun courseDurationsUseTheSameNamesAcrossScreens() {
        assertEquals("3 天速成", durationLabel("SPRINT_3D"))
        assertEquals("2 周课设", durationLabel("course_2w"))
        assertEquals("毕业设计", durationLabel("CAPSTONE"))
    }

    @Test fun customDurationIsPreserved() {
        assertEquals("一个月", durationLabel("一个月"))
        assertEquals("常规周期", durationLabel(""))
    }
}
