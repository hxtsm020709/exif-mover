# Exif Mover

**照片 EXIF，一键照搬到其他照片。**

一款为安卓手机设计的本地 EXIF 复制工具：选一张源照片，查看它的完整元数据，再把拍摄信息批量写入多张目标照片。适用于小米 15，兼容 Android 8.0 及以上。

## 功能

- **全量信息查看**：按目录展示 EXIF、GPS、XMP、IPTC、JFIF、厂商信息等实际包含的字段。
- **一键批量复制**：一张源照片，多选目标照片，逐张报告处理结果。
- **JPEG 原始段迁移**：直接搬移 EXIF、XMP、扩展 XMP、Photoshop/IPTC 段，保留 MakerNote 与内嵌缩略图，不重新压缩画面。
- **跨格式支持**：HEIC、PNG、WebP 等通过 AndroidX ExifInterface 转移常用可写字段。
- **可选同步改名**（默认关闭）：只复制 EXIF 不改文件名；勾选后目标照片按源文件名改名，保留自己的扩展名，重名自动加 `(1)`、`(2)`、`(3)`…。相册目录会先弹出系统授权，再完成改名；确实不支持改名的位置会明确提示原因，EXIF 仍已写入。
- **手动编辑**：拍摄时间、相机、镜头、作者、版权、拍摄参数和 GPS 等。
- **信息文本复制**：一键把全部解析结果复制到系统剪贴板。
- **隐私优先**：无网络权限、无统计、无广告，不申请相册全盘权限，仅访问你选中的照片。

## 使用

1. 在「01 选择源照片」中选择一张照片。
2. 点「复制全部 EXIF」。
3. 在「02 批量套用」中多选目标照片。
4. 如需同时改名，勾选「同时按源照片改名」。
5. 点「写入所选目标照片」并确认。

「手动编辑」会直接修改源照片；批量写入会覆盖目标照片的原有元数据。重要照片请先备份。

### 改名小贴士

- 从系统选择器的 **「内部存储」文件夹** 选择照片时改名最稳定。
- 从相册 / 最近项目中选择时，Android 会弹出「允许修改」授权，点允许即可完成改名。
- 云相册或只读目录可能不支持改名，结果中会列出具体原因，这些照片的 EXIF 仍然写入成功。

## 格式说明

- **JPEG → JPEG**：优先采用原始元数据段复制，完整性最高。
- **HEIC / PNG / WebP / 跨格式**：转移目标格式支持的 EXIF 字段；私有字段、缩略图或部分 XMP/IPTC 可能无法转移。
- 不复制 ICC 色彩配置，避免源照片配置改变目标照片颜色。
- 所有处理先写入临时副本，成功后再写回所选文件，避免中途失败破坏原图。

## 构建

环境：JDK 17、Android SDK 35。

```bash
./gradlew testDebugUnitTest assembleDebug
```

输出：`app/build/outputs/apk/debug/app-debug.apk`。

### ARM64 Linux / 手机 Ubuntu 环境

Google Maven 默认提供 x86_64 AAPT2。如果已有 ARM64 AAPT2，可在构建时指定：

```bash
./gradlew -Pandroid.aapt2FromMavenOverride=/绝对路径/aapt2 \
  testDebugUnitTest assembleDebug
```

核心 JPEG 复制、文件名编号逻辑包含 JVM 单元测试。

## 技术

Kotlin · 原生 Android View · AndroidX ExifInterface · metadata-extractor
