package com.hfutplus.companion.data.yun

data class YunSchool(
    val name: String,
    val host: String,
    val schoolId: String,
    val loginUrl: String = "appLogin",
)

object YunSchoolCatalog {
    val all: List<YunSchool> = listOf(
        // 2027-01 官方学校列表返回的地址（8088 端口 + /m-api），公网可直连。
        YunSchool("合肥工业大学", YunCrypto.DEFAULT_SCHOOL_HOST, "100", "appLoginHGD"),
        YunSchool("合肥大学", "http://210.45.88.131:9008/m-api", "112", "appLogin"),
        YunSchool("安徽大学", "https://sports.aiyyd.com:8000", "215", "appLogin"),
        YunSchool("安徽农业大学", "http://192.168.5.48:8080", "110", "appLogin"),
        YunSchool("安徽建筑大学", "https://sports.aiyyd.com:8000", "140", "appLogin"),
        YunSchool("安徽师范大学", "https://sports.aiyyd.com:8000", "127", "appLogin"),
        YunSchool("安徽医科大学", "https://sports.aiyyd.com:8000", "133", "appLogin"),
        YunSchool("安徽理工大学", "https://sports.aiyyd.com:8000", "173", "appLogin"),
        YunSchool("安徽工业大学", "https://sports.aiyyd.com:8000", "220", "appLogin"),
        YunSchool("合肥幼儿师范高等专科学校", "https://sports.aiyyd.com:8000", "136", "appLogin"),
        YunSchool("宣城职业技术学院", "https://sports.aiyyd.com:8000", "166", "appLogin"),
        YunSchool("滁州学院", "https://tiyu.chzu.edu.cn:8010/m-api", "106", "appLogin"),
    )

    fun default(): YunSchool = all.first()

    fun find(name: String?): YunSchool? =
        all.firstOrNull { it.name == name || it.schoolId == name }

    fun byHost(host: String): YunSchool? =
        all.firstOrNull { it.host.trimEnd('/') == host.trimEnd('/') }
}
