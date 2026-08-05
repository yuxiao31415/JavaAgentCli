package com.yx.paicli;

import com.yx.paicli.config.PaiCliConfig;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class PaicliMain3Application implements CommandLineRunner {


    PaiCliConfig paiCliConfig;

    public PaicliMain3Application(PaiCliConfig paiCliConfig){
        this.paiCliConfig = paiCliConfig;
    }

    public static void main(String[] args) {
        SpringApplication.run(PaicliMain3Application.class, args);
    }


    @Override
    public void run(String[] args) throws Exception {


        String apiKey = paiCliConfig.getApiKey();
        if (apiKey == null || apiKey.isBlank()) {
            System.err.println("❌ 未找到任何 API_KEY，请在 config.json / 环境变量 / .env 文件中设置。");
            System.err.println("   示例: export GLM_API_KEY=your_api_key_here");
            //System.exit(1);
        }

        while(true){
            Thread.sleep(10000);
        }
    }
}
