package com.mkassis37.sehati.data

/**
 * Bilingual, offline medical reference catalogue.
 *
 * This is a naming/unit aid, not a diagnostic reference interval database.
 * A result's reference interval must always come from the performing laboratory.
 */
data class MedicalTestDefinition(
    val id: String,
    val category: String,
    val nameEn: String,
    val nameAr: String,
    val abbreviation: String = "",
    val aliasesEn: List<String> = emptyList(),
    val aliasesAr: List<String> = emptyList(),
    val commonUnits: List<String> = emptyList()
) {
    fun displayName(english: Boolean): String =
        if (english) nameEn else nameAr

    fun allSearchTerms(): List<String> =
        listOf(nameEn, nameAr, abbreviation) + aliasesEn + aliasesAr
}

data class MedicalUnitDefinition(
    val symbol: String,
    val nameEn: String,
    val nameAr: String,
    val dimension: String,
    val aliases: List<String> = emptyList()
)

object MedicalReferenceCatalog {
    val tests: List<MedicalTestDefinition> = listOf(
        // Hematology
        test("cbc", "Hematology", "Complete blood count", "تعداد الدم الكامل", "CBC", listOf("Full blood count"), listOf("صورة الدم الكاملة"), listOf("10^9/L", "10^12/L", "g/dL", "fL", "pg", "%")),
        test("hb", "Hematology", "Hemoglobin", "الهيموغلوبين", "Hb", listOf("Haemoglobin", "HGB", "Hgb", "Hb."), listOf("خضاب الدم"), listOf("g/dL", "g/L", "mmol/L")),
        test("hct", "Hematology", "Hematocrit", "الهيماتوكريت", "HCT", listOf("Packed cell volume", "PCV"), listOf("حجم الخلايا المرصوصة"), listOf("%", "L/L")),
        test("rbc", "Hematology", "Red blood cell count", "عدد كريات الدم الحمراء", "RBC", listOf("Erythrocyte count", "Red blood cells"), listOf("كريات الدم الحمراء"), listOf("10^12/L", "10^6/µL")),
        test("wbc", "Hematology", "White blood cell count", "عدد كريات الدم البيضاء", "WBC", listOf("Leukocyte count"), listOf("كريات الدم البيضاء"), listOf("10^9/L", "10^3/µL")),
        test("plt", "Hematology", "Platelet count", "عدد الصفائح الدموية", "PLT", listOf("Thrombocyte count"), listOf("تعداد الصفيحات"), listOf("10^9/L", "10^3/µL")),
        test("mcv", "Hematology", "Mean corpuscular volume", "متوسط حجم الكرية", "MCV", emptyList(), listOf("حجم الكرية الوسطي"), listOf("fL")),
        test("mch", "Hematology", "Mean corpuscular hemoglobin", "متوسط هيموغلوبين الكرية", "MCH", emptyList(), listOf("كمية الهيموغلوبين الوسطي"), listOf("pg")),
        test("mchc", "Hematology", "Mean corpuscular hemoglobin concentration", "متوسط تركيز هيموغلوبين الكرية", "MCHC", emptyList(), listOf("تركيز الهيموغلوبين الوسطي"), listOf("g/dL", "g/L")),
        test("rdw", "Hematology", "Red cell distribution width", "عرض توزيع كريات الدم الحمراء", "RDW", emptyList(), listOf("تفاوت أحجام الكريات الحمراء"), listOf("%")),
        test("esr", "Hematology", "Erythrocyte sedimentation rate", "سرعة ترسيب الدم", "ESR", listOf("Sedimentation rate"), listOf("سرعة التثفل"), listOf("mm/h")),
        test("retic", "Hematology", "Reticulocyte count", "عدد الخلايا الشبكية", "RETIC", emptyList(), listOf("الخلايا الشبكية"), listOf("%", "10^9/L")),
        test("mpv", "Hematology", "Mean platelet volume", "متوسط حجم الصفائح الدموية", "MPV", listOf("Mean platelet volume", "Mean platelet size"), listOf("حجم الصفيحات الوسطي"), listOf("fL")),
        test("pdw", "Hematology", "Platelet distribution width", "عرض توزيع الصفائح الدموية", "PDW", listOf("Platelet distribution width"), listOf("تفاوت حجم الصفائح"), listOf("fL")),
        test("pct", "Hematology", "Plateletcrit", "نسبة حجم الصفائح الدموية", "PCT", listOf("Platelet crit", "Platelet hematocrit"), listOf("هيماتوكريت الصفائح"), listOf("%", "L/L")),
        test("plcr", "Hematology", "Platelet large cell ratio", "نسبة الصفائح كبيرة الحجم", "P-LCR", listOf("P LCR", "Large platelet cell ratio"), listOf("نسبة الصفائح الكبيرة"), listOf("%")),
        test("plcc", "Hematology", "Platelet large cell count", "عدد الصفائح كبيرة الحجم", "P-LCC", listOf("P LCC", "Large platelet cell count"), listOf("عدد الصفائح الكبيرة"), listOf("10^9/L", "10^3/µL")),
        test("rdw_cv", "Hematology", "Red cell distribution width (CV)", "عرض توزيع كريات الدم الحمراء (CV)", "RDW-CV", listOf("RDW CV", "RDW"), listOf("تفاوت أحجام الكريات الحمراء"), listOf("%")),
        test("rdw_sd", "Hematology", "Red cell distribution width (SD)", "عرض توزيع كريات الدم الحمراء (SD)", "RDW-SD", listOf("RDW SD"), listOf("عرض توزيع الكريات الحمراء بالانحراف المعياري"), listOf("fL")),
        test("neutrophils", "Hematology", "Neutrophils", "العدلات", "NEUT", listOf("Neutrophil", "Neutrophils count", "Neutrophil count"), listOf("الخلايا المتعادلة"), listOf("%", "10^9/L", "10^3/µL", "cells/µL")),
        test("neutrophils_percent", "Hematology", "Neutrophils (%)", "العدلات (%)", "NEUT%", listOf("Neutrophil %", "Neutrophils %", "NEUT %"), listOf("نسبة العدلات"), listOf("%")),
        test("neutrophils_absolute", "Hematology", "Absolute neutrophil count", "العدد المطلق للعدلات", "NEUT#", listOf("NEUT #", "Neutrophils absolute", "Neutrophil absolute", "ANC", "Absolute neutrophils"), listOf("العدلات المطلقة"), listOf("10^9/L", "10^3/µL", "cells/µL")),
        test("lymphocytes", "Hematology", "Lymphocytes", "الخلايا اللمفاوية", "LYM", listOf("Lymphocyte", "Lymphocyte count"), listOf("الخلايا الليمفاوية"), listOf("%", "10^9/L", "10^3/µL", "cells/µL")),
        test("lymphocytes_percent", "Hematology", "Lymphocytes (%)", "الخلايا اللمفاوية (%)", "LYM%", listOf("Lymphocyte %", "Lymphocytes %", "LYM %"), listOf("نسبة الخلايا اللمفاوية"), listOf("%")),
        test("lymphocytes_absolute", "Hematology", "Absolute lymphocyte count", "العدد المطلق للخلايا اللمفاوية", "LYM#", listOf("LYM #", "Lymphocytes absolute", "Lymphocyte absolute", "ALC", "Absolute lymphocytes"), listOf("اللمفاويات المطلقة"), listOf("10^9/L", "10^3/µL", "cells/µL")),
        test("monocytes", "Hematology", "Monocytes", "الخلايا الوحيدة", "MONO", listOf("Monocyte", "Monocyte count"), listOf("الوحيدات"), listOf("%", "10^9/L", "10^3/µL", "cells/µL")),
        test("monocytes_percent", "Hematology", "Monocytes (%)", "الخلايا الوحيدة (%)", "MONO%", listOf("Monocyte %", "Monocytes %", "MONO %"), listOf("نسبة الخلايا الوحيدة"), listOf("%")),
        test("monocytes_absolute", "Hematology", "Absolute monocyte count", "العدد المطلق للخلايا الوحيدة", "MONO#", listOf("MONO #", "Monocytes absolute", "Monocyte absolute"), listOf("الوحيدات المطلقة"), listOf("10^9/L", "10^3/µL", "cells/µL")),
        test("eosinophils", "Hematology", "Eosinophils", "الخلايا الحمضية", "EOS", listOf("Eosinophil", "Eosinophil count", "Eosino"), listOf("الحمضات"), listOf("%", "10^9/L", "10^3/µL", "cells/µL")),
        test("eosinophils_percent", "Hematology", "Eosinophils (%)", "الخلايا الحمضية (%)", "EOS%", listOf("Eosinophil %", "Eosinophils %", "EOSINO %", "EOS %"), listOf("نسبة الخلايا الحمضية"), listOf("%")),
        test("eosinophils_absolute", "Hematology", "Absolute eosinophil count", "العدد المطلق للخلايا الحمضية", "EOS#", listOf("EOS #", "Eosino #", "Eosinophils absolute", "Eosinophil absolute"), listOf("الحمضات المطلقة"), listOf("10^9/L", "10^3/µL", "cells/µL")),
        test("basophils", "Hematology", "Basophils", "الخلايا القاعدية", "BASO", listOf("Basophil", "Basophil count"), listOf("القعدات"), listOf("%", "10^9/L", "10^3/µL", "cells/µL")),
        test("basophils_percent", "Hematology", "Basophils (%)", "الخلايا القاعدية (%)", "BASO%", listOf("Basophil %", "Basophils %", "BASO %"), listOf("نسبة الخلايا القاعدية"), listOf("%")),
        test("basophils_absolute", "Hematology", "Absolute basophil count", "العدد المطلق للخلايا القاعدية", "BASO#", listOf("BASO #", "Basophils absolute", "Basophil absolute"), listOf("القعدات المطلقة"), listOf("10^9/L", "10^3/µL", "cells/µL")),
        test("immature_granulocytes", "Hematology", "Immature granulocytes", "الخلايا المحببة غير الناضجة", "IG", listOf("Immature granulocyte", "IG count"), listOf("المحببات غير الناضجة"), listOf("%", "10^9/L", "10^3/µL")),
        test("immature_granulocytes_percent", "Hematology", "Immature granulocytes (%)", "الخلايا المحببة غير الناضجة (%)", "IG%", listOf("IG %", "Immature granulocyte %"), listOf("نسبة المحببات غير الناضجة"), listOf("%")),
        test("immature_granulocytes_absolute", "Hematology", "Absolute immature granulocyte count", "العدد المطلق للخلايا المحببة غير الناضجة", "IG#", listOf("IG #", "Immature granulocytes absolute"), listOf("المحببات غير الناضجة المطلقة"), listOf("10^9/L", "10^3/µL")),
        test("nucleated_rbc", "Hematology", "Nucleated red blood cells", "كريات الدم الحمراء المنواة", "NRBC", listOf("Nucleated RBC", "NRBC count"), listOf("الخلايا الحمراء المنواة"), listOf("%", "10^9/L", "10^3/µL")),
        test("nucleated_rbc_percent", "Hematology", "Nucleated red blood cells (%)", "كريات الدم الحمراء المنواة (%)", "NRBC%", listOf("NRBC %", "Nucleated RBC %"), listOf("نسبة الكريات الحمراء المنواة"), listOf("%")),
        test("nucleated_rbc_absolute", "Hematology", "Absolute nucleated red blood cell count", "العدد المطلق لكريات الدم الحمراء المنواة", "NRBC#", listOf("NRBC #", "Nucleated RBC absolute"), listOf("عدد الكريات الحمراء المنواة"), listOf("10^9/L", "10^3/µL")),
        test("retic_absolute", "Hematology", "Absolute reticulocyte count", "العدد المطلق للخلايا الشبكية", "RETIC#", listOf("Reticulocytes absolute", "RET #"), listOf("الخلايا الشبكية المطلقة"), listOf("10^9/L", "10^3/µL")),
        test("pt", "Coagulation", "Prothrombin time", "زمن البروثرومبين", "PT", emptyList(), listOf("زمن التخثر الخارجي"), listOf("s")),
        test("inr", "Coagulation", "International normalized ratio", "النسبة المعيارية الدولية", "INR", emptyList(), listOf("النسبة الدولية المعيارية"), emptyList()),
        test("aptt", "Coagulation", "Activated partial thromboplastin time", "زمن الثرومبوبلاستين الجزئي المنشط", "aPTT", listOf("PTT"), listOf("زمن التخثر الجزئي"), listOf("s")),
        test("fibrinogen", "Coagulation", "Fibrinogen", "الفيبرينوجين", "FIB", listOf("Factor I"), listOf("عامل التخثر الأول"), listOf("g/L", "mg/dL")),
        test("ddimer", "Coagulation", "D-dimer", "دي-دايمر", "D-dimer", emptyList(), listOf("ثنائي دي"), listOf("mg/L FEU", "µg/mL FEU", "ng/mL")),

        // Chemistry, renal and electrolytes
        test("glucose_fasting", "Clinical chemistry", "Fasting plasma glucose", "سكر الدم الصائم", "FPG", listOf("Fasting blood sugar", "FBS"), listOf("الغلوكوز الصائم"), listOf("mg/dL", "mmol/L")),
        test("glucose_random", "Clinical chemistry", "Random blood glucose", "سكر الدم العشوائي", "RBG", listOf("Random blood sugar", "RBS"), listOf("الغلوكوز العشوائي"), listOf("mg/dL", "mmol/L")),
        test("hba1c", "Clinical chemistry", "Hemoglobin A1c", "الهيموغلوبين السكري التراكمي", "HbA1c", listOf("Glycated hemoglobin", "A1C"), listOf("السكر التراكمي"), listOf("%", "mmol/mol")),
        test("urea", "Renal", "Urea", "اليوريا", "UREA", listOf("Blood urea"), listOf("البولة"), listOf("mg/dL", "mmol/L")),
        test("bun", "Renal", "Blood urea nitrogen", "نيتروجين يوريا الدم", "BUN", emptyList(), listOf("نيتروجين البولة"), listOf("mg/dL", "mmol/L")),
        test("creatinine", "Renal", "Creatinine", "الكرياتينين", "CREA", listOf("Serum creatinine"), listOf("كرياتينين المصل"), listOf("mg/dL", "µmol/L")),
        test("egfr", "Renal", "Estimated glomerular filtration rate", "معدل الترشيح الكبيبي المقدّر", "eGFR", listOf("Estimated GFR"), listOf("وظائف الترشيح الكلوي"), listOf("mL/min/1.73 m²")),
        test("uric_acid", "Renal", "Uric acid", "حمض اليوريك", "UA", listOf("Urate"), listOf("حمض البول"), listOf("mg/dL", "µmol/L")),
        test("sodium", "Electrolytes", "Sodium", "الصوديوم", "Na", listOf("Serum sodium"), listOf("صوديوم الدم"), listOf("mmol/L", "mEq/L")),
        test("potassium", "Electrolytes", "Potassium", "البوتاسيوم", "K", listOf("Serum potassium"), listOf("بوتاسيوم الدم"), listOf("mmol/L", "mEq/L")),
        test("chloride", "Electrolytes", "Chloride", "الكلوريد", "Cl", listOf("Serum chloride"), listOf("كلور الدم"), listOf("mmol/L", "mEq/L")),
        test("bicarbonate", "Electrolytes", "Bicarbonate", "البيكربونات", "HCO3", listOf("Total CO2"), listOf("ثاني أكسيد الكربون الكلي"), listOf("mmol/L", "mEq/L")),
        test("calcium", "Electrolytes", "Calcium", "الكالسيوم", "Ca", listOf("Total calcium"), listOf("كالسيوم الدم"), listOf("mg/dL", "mmol/L")),
        test("ionized_calcium", "Electrolytes", "Ionized calcium", "الكالسيوم المتأين", "iCa", emptyList(), listOf("الكالسيوم الحر"), listOf("mmol/L")),
        test("magnesium", "Electrolytes", "Magnesium", "المغنيسيوم", "Mg", emptyList(), listOf("مغنيزيوم"), listOf("mg/dL", "mmol/L")),
        test("phosphate", "Electrolytes", "Phosphate", "الفوسفات", "PO4", listOf("Inorganic phosphorus"), listOf("الفوسفور"), listOf("mg/dL", "mmol/L")),

        // Liver and proteins
        test("alt", "Liver", "Alanine aminotransferase", "ناقلة أمين الألانين", "ALT", listOf("SGPT"), listOf("إنزيم الكبد ALT"), listOf("U/L", "IU/L")),
        test("ast", "Liver", "Aspartate aminotransferase", "ناقلة أمين الأسبارتات", "AST", listOf("SGOT"), listOf("إنزيم الكبد AST"), listOf("U/L", "IU/L")),
        test("alp", "Liver", "Alkaline phosphatase", "الفوسفاتاز القلوي", "ALP", emptyList(), listOf("إنزيم الفوسفاتاز القلوي"), listOf("U/L", "IU/L")),
        test("ggt", "Liver", "Gamma-glutamyl transferase", "ناقلة غاما غلوتاميل", "GGT", listOf("Gamma GT"), listOf("جاما جي تي"), listOf("U/L", "IU/L")),
        test("bilirubin_total", "Liver", "Total bilirubin", "البيليروبين الكلي", "TBIL", emptyList(), listOf("الصفراء الكلية"), listOf("mg/dL", "µmol/L")),
        test("bilirubin_direct", "Liver", "Direct bilirubin", "البيليروبين المباشر", "DBIL", listOf("Conjugated bilirubin"), listOf("الصفراء المباشرة"), listOf("mg/dL", "µmol/L")),
        test("albumin", "Proteins", "Albumin", "الألبومين", "ALB", listOf("Serum albumin"), listOf("زلال الدم"), listOf("g/dL", "g/L")),
        test("total_protein", "Proteins", "Total protein", "البروتين الكلي", "TP", emptyList(), listOf("البروتينات الكلية"), listOf("g/dL", "g/L")),
        test("globulin", "Proteins", "Globulin", "الغلوبولين", "GLOB", emptyList(), listOf("غلوبولين الدم"), listOf("g/dL", "g/L")),

        // Lipids and cardiac
        test("cholesterol_total", "Lipids", "Total cholesterol", "الكوليسترول الكلي", "TC", emptyList(), listOf("الكوليسترول"), listOf("mg/dL", "mmol/L")),
        test("ldl", "Lipids", "Low-density lipoprotein cholesterol", "كوليسترول البروتين الدهني منخفض الكثافة", "LDL-C", listOf("LDL cholesterol"), listOf("الكوليسترول الضار"), listOf("mg/dL", "mmol/L")),
        test("hdl", "Lipids", "High-density lipoprotein cholesterol", "كوليسترول البروتين الدهني مرتفع الكثافة", "HDL-C", listOf("HDL cholesterol"), listOf("الكوليسترول النافع"), listOf("mg/dL", "mmol/L")),
        test("triglycerides", "Lipids", "Triglycerides", "الدهون الثلاثية", "TG", listOf("Triacylglycerol"), listOf("ثلاثي الغليسريد"), listOf("mg/dL", "mmol/L")),
        test("troponin_i", "Cardiac", "Troponin I", "تروبونين I", "cTnI", emptyList(), listOf("التروبونين القلبي الأول"), listOf("ng/L", "ng/mL")),
        test("troponin_t", "Cardiac", "Troponin T", "تروبونين T", "cTnT", emptyList(), listOf("التروبونين القلبي تي"), listOf("ng/L", "ng/mL")),
        test("ck", "Cardiac", "Creatine kinase", "كرياتين كيناز", "CK", listOf("Creatine phosphokinase", "CPK"), listOf("إنزيم العضلات"), listOf("U/L")),
        test("ckmb", "Cardiac", "Creatine kinase-MB", "كرياتين كيناز MB", "CK-MB", emptyList(), listOf("الجزء القلبي من إنزيم العضلات"), listOf("U/L", "ng/mL")),
        test("bnp", "Cardiac", "B-type natriuretic peptide", "الببتيد المدر للصوديوم من النوع B", "BNP", emptyList(), listOf("بي إن بي"), listOf("pg/mL")),
        test("ntprobnp", "Cardiac", "NT-proBNP", "الجزء الأميني الطرفي من طليعة BNP", "NT-proBNP", emptyList(), listOf("إن تي برو بي إن بي"), listOf("pg/mL")),

        // Endocrinology
        test("tsh", "Endocrinology", "Thyroid-stimulating hormone", "الهرمون المنبه للغدة الدرقية", "TSH", listOf("Thyrotropin"), listOf("الهرمون المحفز للدرقية"), listOf("mIU/L", "µIU/mL")),
        test("ft4", "Endocrinology", "Free thyroxine", "الثيروكسين الحر", "FT4", listOf("Free T4"), listOf("هرمون T4 الحر"), listOf("ng/dL", "pmol/L")),
        test("ft3", "Endocrinology", "Free triiodothyronine", "ثلاثي يودوثيرونين الحر", "FT3", listOf("Free T3"), listOf("هرمون T3 الحر"), listOf("pg/mL", "pmol/L")),
        test("t4_total", "Endocrinology", "Total thyroxine", "الثيروكسين الكلي", "T4", emptyList(), listOf("هرمون T4 الكلي"), listOf("µg/dL", "nmol/L")),
        test("t3_total", "Endocrinology", "Total triiodothyronine", "ثلاثي يودوثيرونين الكلي", "T3", emptyList(), listOf("هرمون T3 الكلي"), listOf("ng/dL", "nmol/L")),
        test("cortisol", "Endocrinology", "Cortisol", "الكورتيزول", "CORT", listOf("Serum cortisol"), listOf("هرمون الكورتيزول"), listOf("µg/dL", "nmol/L")),
        test("insulin", "Endocrinology", "Insulin", "الإنسولين", "INS", emptyList(), listOf("هرمون الإنسولين"), listOf("µIU/mL", "pmol/L")),
        test("pth", "Endocrinology", "Parathyroid hormone", "هرمون الغدة جار الدرقية", "PTH", listOf("Intact PTH"), listOf("الهرمون الجار درقي"), listOf("pg/mL", "pmol/L")),

        // Vitamins, iron and inflammation
        test("vitd", "Vitamins", "25-hydroxy vitamin D", "فيتامين د (25-هيدروكسي)", "25-OH D", listOf("Vitamin D", "25(OH)D"), listOf("فيتامين دال"), listOf("ng/mL", "nmol/L")),
        test("vitb12", "Vitamins", "Vitamin B12", "فيتامين ب12", "B12", listOf("Cobalamin"), listOf("كوبالامين"), listOf("pg/mL", "pmol/L")),
        test("folate", "Vitamins", "Folate", "الفولات", "FOL", listOf("Folic acid", "Vitamin B9"), listOf("حمض الفوليك"), listOf("ng/mL", "nmol/L")),
        test("ferritin", "Iron studies", "Ferritin", "الفيريتين", "FER", listOf("Serum ferritin"), listOf("مخزون الحديد"), listOf("ng/mL", "µg/L")),
        test("iron", "Iron studies", "Serum iron", "حديد المصل", "Fe", listOf("Iron level"), listOf("الحديد"), listOf("µg/dL", "µmol/L")),
        test("tibc", "Iron studies", "Total iron-binding capacity", "السعة الكلية لارتباط الحديد", "TIBC", emptyList(), listOf("القدرة الرابطة الكلية للحديد"), listOf("µg/dL", "µmol/L")),
        test("transferrin", "Iron studies", "Transferrin", "الترانسفيرين", "TRF", emptyList(), listOf("ناقل الحديد"), listOf("g/L")),
        test("crp", "Inflammation", "C-reactive protein", "البروتين المتفاعل C", "CRP", emptyList(), listOf("سي آر بي"), listOf("mg/L", "mg/dL")),
        test("hscrp", "Inflammation", "High-sensitivity C-reactive protein", "البروتين المتفاعل C عالي الحساسية", "hs-CRP", emptyList(), listOf("سي آر بي عالي الحساسية"), listOf("mg/L")),

        // Urine and stool
        test("urinalysis", "Urinalysis", "Urinalysis", "تحليل البول", "UA", listOf("Urine routine examination"), listOf("فحص البول الروتيني"), emptyList()),
        test("urine_protein", "Urinalysis", "Urine protein", "بروتين البول", "UP", listOf("Protein in urine"), listOf("زلال البول"), listOf("mg/dL", "g/L")),
        test("urine_albumin", "Urinalysis", "Urine albumin", "ألبومين البول", "UAC", listOf("Microalbumin"), listOf("الزلال الدقيق في البول"), listOf("mg/L")),
        test("acr", "Urinalysis", "Urine albumin-to-creatinine ratio", "نسبة ألبومين البول إلى الكرياتينين", "ACR", emptyList(), listOf("نسبة الزلال إلى الكرياتينين"), listOf("mg/g", "mg/mmol")),
        test("urine_culture", "Microbiology", "Urine culture", "زراعة البول", "UC", listOf("Urine C&S"), listOf("مزرعة البول"), emptyList()),
        test("stool_analysis", "Stool", "Stool analysis", "تحليل البراز", "STOOL", listOf("Faecal examination"), listOf("فحص البراز"), emptyList()),
        test("stool_occult_blood", "Stool", "Fecal occult blood", "الدم الخفي في البراز", "FOBT", listOf("Occult blood in stool"), listOf("فحص الدم الخفي"), emptyList()),
        test("stool_calprotectin", "Gastroenterology", "Fecal calprotectin", "كالبروتكتين البراز", "FC", emptyList(), listOf("كال بروتكتين"), listOf("µg/g")),

        // Microbiology and serology
        test("blood_culture", "Microbiology", "Blood culture", "زراعة الدم", "BC", emptyList(), listOf("مزرعة الدم"), emptyList()),
        test("hbsag", "Serology", "Hepatitis B surface antigen", "مستضد سطح التهاب الكبد B", "HBsAg", emptyList(), listOf("مستضد فيروس الكبد ب"), emptyList()),
        test("anti_hcv", "Serology", "Hepatitis C antibody", "الأجسام المضادة لفيروس التهاب الكبد C", "Anti-HCV", listOf("HCV Ab"), listOf("أجسام مضادة لفيروس سي"), emptyList()),
        test("hiv", "Serology", "HIV antigen/antibody test", "فحص مستضد وأجسام فيروس نقص المناعة", "HIV Ag/Ab", emptyList(), listOf("فحص الإيدز"), emptyList()),
        test("rpr", "Serology", "Rapid plasma reagin", "اختبار الرياجين البلازمي السريع", "RPR", emptyList(), listOf("فحص الزهري"), emptyList()),
        test("aso", "Serology", "Antistreptolysin O titre", "عيار مضاد الستربتوليزين O", "ASO", listOf("ASOT"), listOf("عيار أضداد المكورات العقدية"), listOf("IU/mL")),
        test("rf", "Immunology", "Rheumatoid factor", "العامل الروماتويدي", "RF", emptyList(), listOf("عامل الروماتويد"), listOf("IU/mL")),
        test("ana", "Immunology", "Antinuclear antibodies", "الأجسام المضادة للنواة", "ANA", emptyList(), listOf("أضداد النواة"), emptyList()),
        test("anti_ccp", "Immunology", "Anti-CCP antibodies", "الأجسام المضادة للببتيد السيتروليني الحلقي", "Anti-CCP", emptyList(), listOf("أضداد CCP"), listOf("U/mL")),

        // Reproductive and pregnancy
        test("hcg", "Reproductive health", "Human chorionic gonadotropin", "موجهة الغدد التناسلية المشيمائية البشرية", "hCG", listOf("Pregnancy test", "Beta-hCG"), listOf("هرمون الحمل"), listOf("mIU/mL", "IU/L")),
        test("lh", "Reproductive health", "Luteinizing hormone", "الهرمون الملوتن", "LH", emptyList(), listOf("الهرمون اللوتيني"), listOf("mIU/mL", "IU/L")),
        test("fsh", "Reproductive health", "Follicle-stimulating hormone", "الهرمون المنبه للجريب", "FSH", emptyList(), listOf("الهرمون المنشط للحويصلات"), listOf("mIU/mL", "IU/L")),
        test("prolactin", "Reproductive health", "Prolactin", "البرولاكتين", "PRL", listOf("Prolactin hormone"), listOf("هرمون الحليب"), listOf("ng/mL", "mIU/L")),
        test("estradiol", "Reproductive health", "Estradiol", "الإستراديول", "E2", listOf("Oestradiol"), listOf("هرمون الإستروجين E2"), listOf("pg/mL", "pmol/L")),
        test("progesterone", "Reproductive health", "Progesterone", "البروجستيرون", "P4", emptyList(), listOf("هرمون البروجسترون"), listOf("ng/mL", "nmol/L")),
        test("testosterone", "Reproductive health", "Testosterone", "التستوستيرون", "TESTO", emptyList(), listOf("هرمون الذكورة"), listOf("ng/dL", "nmol/L")),
        test("psa", "Urology", "Prostate-specific antigen", "مستضد البروستاتا النوعي", "PSA", listOf("Total PSA"), listOf("فحص البروستاتا"), listOf("ng/mL")),

        // Blood gases and critical care
        test("ph", "Blood gases", "Blood pH", "الرقم الهيدروجيني للدم", "pH", emptyList(), listOf("حموضة الدم"), emptyList()),
        test("pao2", "Blood gases", "Arterial oxygen partial pressure", "الضغط الجزئي للأكسجين الشرياني", "PaO2", emptyList(), listOf("أكسجين الدم الشرياني"), listOf("mmHg", "kPa")),
        test("paco2", "Blood gases", "Arterial carbon dioxide partial pressure", "الضغط الجزئي لثاني أكسيد الكربون الشرياني", "PaCO2", emptyList(), listOf("ثاني أكسيد الكربون الشرياني"), listOf("mmHg", "kPa")),
        test("lactate", "Blood gases", "Lactate", "اللاكتات", "LAC", listOf("Lactic acid"), listOf("حمض اللاكتيك"), listOf("mmol/L", "mg/dL"))
    )

    val units: List<MedicalUnitDefinition> = listOf(
        unit("g/dL", "grams per decilitre", "غرام/ديسيلتر", "mass_concentration", "g per dL"),
        unit("g/L", "grams per litre", "غرام/لتر", "mass_concentration"),
        unit("mg/dL", "milligrams per decilitre", "ملغ/ديسيلتر", "mass_concentration"),
        unit("mg/L", "milligrams per litre", "ملغ/لتر", "mass_concentration"),
        unit("µg/dL", "micrograms per decilitre", "ميكروغرام/ديسيلتر", "mass_concentration", "ug/dL", "mcg/dL"),
        unit("µg/L", "micrograms per litre", "ميكروغرام/لتر", "mass_concentration", "ug/L", "mcg/L"),
        unit("ng/mL", "nanograms per millilitre", "نانوجرام/مل", "mass_concentration"),
        unit("ng/L", "nanograms per litre", "نانوجرام/لتر", "mass_concentration"),
        unit("pg/mL", "picograms per millilitre", "بيكوغرام/مل", "mass_concentration"),
        unit("mmol/L", "millimoles per litre", "مليمول/لتر", "molar_concentration"),
        unit("µmol/L", "micromoles per litre", "ميكرومول/لتر", "molar_concentration", "umol/L"),
        unit("nmol/L", "nanomoles per litre", "نانومول/لتر", "molar_concentration"),
        unit("pmol/L", "picomoles per litre", "بيكومول/لتر", "molar_concentration"),
        unit("mEq/L", "milliequivalents per litre", "ملي مكافئ/لتر", "equivalent_concentration", "meq/L"),
        unit("IU/L", "international units per litre", "وحدة دولية/لتر", "activity_concentration"),
        unit("U/L", "units per litre", "وحدة/لتر", "activity_concentration"),
        unit("mIU/L", "milli-international units per litre", "ميلي وحدة دولية/لتر", "activity_concentration"),
        unit("µIU/mL", "micro-international units per millilitre", "ميكرو وحدة دولية/مل", "activity_concentration", "uIU/mL"),
        unit("mL/min/1.73 m²", "millilitres per minute per 1.73 square metres", "مل/دقيقة/1.73 م²", "filtration_rate"),
        unit("10^9/L", "billions per litre", "مليار/لتر", "cell_concentration"),
        unit("10^12/L", "trillions per litre", "تريليون/لتر", "cell_concentration"),
        unit("10^3/µL", "thousands per microlitre", "ألف/ميكرولتر", "cell_concentration", "10^3/uL", "x10^3/uL", "×10^3/µL"),
        unit("L/L", "litres per litre", "لتر/لتر", "volume_fraction"),
        unit("10^6/µL", "millions per microlitre", "مليون/ميكرولتر", "cell_concentration"),
        unit("fL", "femtolitres", "فيمتولتر", "volume"),
        unit("pg", "picograms", "بيكوغرام", "mass"),
        unit("%", "percent", "بالمئة", "ratio"),
        unit("mm/h", "millimetres per hour", "ملم/ساعة", "sedimentation_rate"),
        unit("s", "seconds", "ثانية", "time", "sec"),
        unit("min", "minutes", "دقيقة", "time"),
        unit("mmHg", "millimetres of mercury", "ملم زئبق", "pressure"),
        unit("kPa", "kilopascals", "كيلوباسكال", "pressure"),
        unit("mL", "millilitres", "ملليلتر", "volume"),
        unit("L", "litres", "لتر", "volume"),
        unit("kg", "kilograms", "كيلوغرام", "mass"),
        unit("g", "grams", "غرام", "mass"),
        unit("mg", "milligrams", "ملغ", "mass"),
        unit("µg", "micrograms", "ميكروغرام", "mass", "ug", "mcg"),
        unit("ng", "nanograms", "نانوجرام", "mass"),
        unit("m²", "square metres", "متر مربع", "area"),
        unit("copies/mL", "copies per millilitre", "نسخة/مل", "molecular_load"),
        unit("IU/mL", "international units per millilitre", "وحدة دولية/مل", "activity_concentration"),
        unit("mIU/mL", "milli-international units per millilitre", "ميلي وحدة دولية/مل", "activity_concentration"),
        unit("µg/g", "micrograms per gram", "ميكروغرام/غرام", "mass_ratio"),
        unit("mg/g", "milligrams per gram", "ملغ/غرام", "mass_ratio"),
        unit("mg/mmol", "milligrams per millimole", "ملغ/مليمول", "mass_ratio"),
        unit("mmol/mol", "millimoles per mole", "مليمول/مول", "molar_ratio"),
        unit("FEU", "fibrinogen-equivalent units", "وحدات مكافئ الفيبرينوجين", "assay_unit")
    )

    private fun test(
        id: String, category: String, en: String, ar: String, abbr: String = "",
        aliasesEn: List<String> = emptyList(), aliasesAr: List<String> = emptyList(),
        units: List<String> = emptyList()
    ) = MedicalTestDefinition(id, category, en, ar, abbr, aliasesEn, aliasesAr, units)

    private fun unit(
        symbol: String, en: String, ar: String, dimension: String, vararg aliases: String
    ) = MedicalUnitDefinition(symbol, en, ar, dimension, aliases.toList())

    fun search(query: String): List<MedicalTestDefinition> {
        val needle = query.trim().lowercase()
        if (needle.isBlank()) return tests
        return tests.filter { definition ->
            definition.allSearchTerms().any { it.lowercase().contains(needle) }
        }
    }

    fun findUnit(input: String): MedicalUnitDefinition? {
        val normalized = input.trim().lowercase().replace("μ", "µ")
        return units.firstOrNull {
            it.symbol.lowercase().replace("μ", "µ") == normalized ||
                it.aliases.any { alias -> alias.lowercase().replace("μ", "µ") == normalized }
        }
    }
}
