package com.example.qavlen.storage

import com.mongodb.client.model.Filters
import com.mongodb.client.model.Updates
import de.quadrixyt.qavlen.storage.mongodb.MongoStorage
import org.bson.BsonDocument

fun main() {
    MongoStorage.connect {
        uri(System.getenv("MONGODB_URI") ?: "mongodb://localhost:27017")
        database("qavlen")
    }.use { mongo ->
        val players = mongo.collection("players", BsonDocument::class.java)
        players.findOneAndUpdate(Filters.eq("uuid", "demo"), Updates.set("score", 12), upsert = true)
        val topPlayers = players.find {
            gte("score", 10)
            sortDescending("score")
            limit(10)
        }
        println("Matching players: ${topPlayers.size}")
    }
}
