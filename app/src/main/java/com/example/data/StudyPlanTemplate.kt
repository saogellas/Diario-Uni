package com.example.data

data class StudyPlanTemplate(
    val id: String,
    val universityName: String,
    val degreeName: String,
    val degreeLevel: String,
    val items: List<TemplateItem>
)

data class TemplateItem(
    val courseName: String,
    val credits: Int,
    val year: Int,
    val semester: Int,
    val type: String = "Obbligatorio",
    val area: String = "Base"
)

object TemplateProvider {
    val templates = listOf(
        StudyPlanTemplate(
            id = "polimi_inf_tri",
            universityName = "Politecnico di Milano",
            degreeName = "Ingegneria Informatica",
            degreeLevel = "Triennale",
            items = listOf(
                TemplateItem("Analisi Matematica 1", 10, 1, 1),
                TemplateItem("Informatica e Elementi di Informatica", 5, 1, 1),
                TemplateItem("Fisica 1", 10, 1, 1),
                TemplateItem("Geometria e Algebra Lineare", 10, 1, 2),
                TemplateItem("Analisi Matematica 2", 10, 1, 2),
                TemplateItem("Fondamenti di Automatica", 10, 2, 1),
                TemplateItem("Fondamenti di Elettronica", 10, 2, 1),
                TemplateItem("Reti Logiche", 5, 2, 1),
                TemplateItem("Architettura dei Calcolatori", 10, 2, 2),
                TemplateItem("Basi di Dati", 10, 2, 2),
                TemplateItem("Ingegneria del Software", 10, 3, 1),
                TemplateItem("Prova Finale", 5, 3, 2, type = "Tesi")
            )
        ),
        StudyPlanTemplate(
            id = "polimi_gest_tri",
            universityName = "Politecnico di Milano",
            degreeName = "Ingegneria Gestionale",
            degreeLevel = "Triennale",
            items = listOf(
                TemplateItem("Analisi Matematica 1", 10, 1, 1),
                TemplateItem("Economia e Organizzazione Aziendale", 10, 1, 1),
                TemplateItem("Fondamenti di Informatica", 5, 1, 1),
                TemplateItem("Chimica", 10, 1, 2),
                TemplateItem("Fisica Sperimentale", 10, 1, 2),
                TemplateItem("Analisi Matematica 2", 10, 1, 2)
            )
        ),
        StudyPlanTemplate(
            id = "unibo_inf_tri",
            universityName = "Università di Bologna",
            degreeName = "Informatica",
            degreeLevel = "Triennale",
            items = listOf(
                TemplateItem("Architettura degli Elaboratori", 12, 1, 1),
                TemplateItem("Programmazione", 12, 1, 1),
                TemplateItem("Analisi Matematica", 12, 1, 2),
                TemplateItem("Algoritmi e Strutture Dati", 12, 2, 1),
                TemplateItem("Sistemi Operativi", 12, 2, 1),
                TemplateItem("Basi di Dati", 9, 2, 2)
            )
        )
    )
}
