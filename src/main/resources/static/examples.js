const base=location.origin+'/v1'
export const examples={
  curl:`curl ${base}/chat/completions \\
  -H "Authorization: Bearer $HUB_KEY" \\
  -H "Content-Type: application/json" \\
  -d '{"model":"gpt-4o","messages":[{"role":"user","content":"你好"}]}'`,
  Python:`import os
from openai import OpenAI

client = OpenAI(base_url="${base}", api_key=os.environ["HUB_KEY"])
reply = client.chat.completions.create(
    model="gpt-4o", messages=[{"role": "user", "content": "你好"}]
)
print(reply.choices[0].message.content)`,
  Java:`import java.net.URI;
import java.net.http.*;

class Demo {
    public static void main(String[] args) throws Exception {
        String body = """
            {"model":"gpt-4o","messages":[{"role":"user","content":"你好"}]}
            """;
        var request = HttpRequest.newBuilder(URI.create("${base}/chat/completions"))
            .header("Content-Type","application/json")
            .header("Authorization","Bearer " + System.getenv("HUB_KEY"))
            .POST(HttpRequest.BodyPublishers.ofString(body)).build();
        System.out.println(HttpClient.newHttpClient()
            .send(request,HttpResponse.BodyHandlers.ofString()).body());
    }
}`
}
