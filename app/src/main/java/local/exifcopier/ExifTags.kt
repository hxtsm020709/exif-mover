package local.exifcopier

object ExifTags {
    // Public ExifInterface tag names. Structural offsets and encoded image dimensions are
    // deliberately excluded from cross-format copying to protect the target image.
    val copyable = listOf(
        "ImageDescription", "Make", "Model", "Orientation", "XResolution", "YResolution",
        "ResolutionUnit", "Software", "DateTime", "Artist", "Copyright", "ExposureTime",
        "FNumber", "ExposureProgram", "SpectralSensitivity", "PhotographicSensitivity",
        "ISOSpeedRatings", "SensitivityType", "StandardOutputSensitivity",
        "RecommendedExposureIndex", "ISOSpeed", "ISOSpeedLatitudeyyy", "ISOSpeedLatitudezzz",
        "ExifVersion", "DateTimeOriginal", "DateTimeDigitized", "OffsetTime",
        "OffsetTimeOriginal", "OffsetTimeDigitized", "ComponentsConfiguration",
        "CompressedBitsPerPixel", "ShutterSpeedValue", "ApertureValue", "BrightnessValue",
        "ExposureBiasValue", "MaxApertureValue", "SubjectDistance", "MeteringMode",
        "LightSource", "Flash", "FocalLength", "SubjectArea", "UserComment", "SubSecTime",
        "SubSecTimeOriginal", "SubSecTimeDigitized", "FlashpixVersion", "ColorSpace",
        "RelatedSoundFile", "FlashEnergy", "SpatialFrequencyResponse",
        "FocalPlaneXResolution", "FocalPlaneYResolution", "FocalPlaneResolutionUnit",
        "SubjectLocation", "ExposureIndex", "SensingMethod", "FileSource", "SceneType",
        "CFAPattern", "CustomRendered", "ExposureMode", "WhiteBalance", "DigitalZoomRatio",
        "FocalLengthIn35mmFilm", "SceneCaptureType", "GainControl", "Contrast", "Saturation",
        "Sharpness", "DeviceSettingDescription", "SubjectDistanceRange", "ImageUniqueID",
        "CameraOwnerName", "BodySerialNumber", "LensSpecification", "LensMake", "LensModel",
        "LensSerialNumber", "Gamma", "InteroperabilityIndex", "GPSVersionID",
        "GPSLatitudeRef", "GPSLatitude", "GPSLongitudeRef", "GPSLongitude", "GPSAltitudeRef",
        "GPSAltitude", "GPSTimeStamp", "GPSSatellites", "GPSStatus", "GPSMeasureMode",
        "GPSDOP", "GPSSpeedRef", "GPSSpeed", "GPSTrackRef", "GPSTrack",
        "GPSImgDirectionRef", "GPSImgDirection", "GPSMapDatum", "GPSDestLatitudeRef",
        "GPSDestLatitude", "GPSDestLongitudeRef", "GPSDestLongitude", "GPSDestBearingRef",
        "GPSDestBearing", "GPSDestDistanceRef", "GPSDestDistance", "GPSProcessingMethod",
        "GPSAreaInformation", "GPSDateStamp", "GPSDifferential", "GPSHPositioningError"
    ).distinct()

    val editable = linkedMapOf(
        "DateTimeOriginal" to "拍摄时间",
        "DateTimeDigitized" to "数字化时间",
        "DateTime" to "修改时间",
        "Make" to "相机品牌",
        "Model" to "相机型号",
        "LensModel" to "镜头型号",
        "Software" to "软件",
        "Artist" to "作者",
        "Copyright" to "版权",
        "ImageDescription" to "图像描述",
        "UserComment" to "用户备注",
        "Orientation" to "方向（1–8）",
        "ExposureTime" to "快门（秒，如 1/125）",
        "FNumber" to "光圈（如 1.8）",
        "PhotographicSensitivity" to "ISO",
        "FocalLength" to "焦距 mm",
        "FocalLengthIn35mmFilm" to "等效焦距 mm",
        "ExposureBiasValue" to "曝光补偿",
        "Flash" to "闪光灯数值",
        "WhiteBalance" to "白平衡（0 自动 / 1 手动）"
    )
}
