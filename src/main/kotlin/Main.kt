import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.bson.Document
import com.mongodb.client.MongoClients
import com.mongodb.client.MongoDatabase
import com.mongodb.client.MongoCollection
import io.ktor.client.HttpClient
import io.ktor.client.call.*
import io.ktor.client.engine.cio.*
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.serialization.kotlinx.json.json
import io.ktor.client.request.get
import kotlinx.coroutines.runBlocking
import java.util.Scanner

@Serializable
data class University(
    val name: String,
    val country: String,
    val alpha_two_code: String,
    val state_province: String? = null,
    val web_pages: List<String>,
    val domains: List<String>
)

fun main() = runBlocking {
    val client = HttpClient(CIO) {
        install(ContentNegotiation) {
            json(Json {
                prettyPrint = true
                isLenient = true
                ignoreUnknownKeys = true
            })
        }
    }

    val mongoClient = MongoClients.create("mongodb://localhost:27017")
    val database: MongoDatabase = mongoClient.getDatabase("universities")
    val collection: MongoCollection<Document> = database.getCollection("universities")

    val scanner = Scanner(System.`in`)
    var country: String

    while (true) {
        println("Выберите страну:")
        println("1) Россия")
        println("2) Франция")
        println("3) Италия")
        println("4) Выйти")

        val choice = scanner.nextLine()
        when (choice) {
            "1" -> country = "Russian Federation"
            "2" -> country = "France"
            "3" -> country = "Italy"
            "4" -> break
            else -> {
                println("Вы выбрали несуществующий пункт. Попробуйте снова.")
                continue
            }
        }

        collection.deleteMany(Document())

        val url = "http://universities.hipolabs.com/search?country=${country.replace(" ", "%20")}"

        try {
            val universities: List<University> = client.get(url).body()

            for (university in universities) {
                val doc = Document(mapOf(
                    "name" to university.name,
                    "country" to university.country,
                    "alpha_two_code" to university.alpha_two_code,
                    "state_province" to university.state_province,  // Будет null, если поле отсутствовало
                    "web_pages" to university.web_pages,
                    "domains" to university.domains
                ))
                collection.insertOne(doc)
            }

            println("Данные загружены в базу.")

            while (true) {
                print("Введите название искомого вуза: ")
                val query = scanner.nextLine()

                val found = collection.find(Document("name", query)).first()
                if (found != null) {
                    println("Найден вуз:")
                    println("Название: ${found["name"]}")
                    println("Страна: ${found["country"]}")
                    println("Код страны: ${found["alpha_two_code"]}")
                    println("Штат/провинция: ${found["state_province"] ?: "Не указано"}")
                    println("Веб‑страницы: ${found["web_pages"]}")
                    println("Домены: ${found["domains"]}")
                    break
                } else {
                    println("Такого вуза нет в списке. Попробуйте ещё раз.")
                }
            }
        } catch (e: Exception) {
            println("Ошибка при загрузке данных: ${e.message}")
        }
    }

    client.close()
    mongoClient.close()
    scanner.close()
}
