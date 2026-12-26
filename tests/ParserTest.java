package ru.mot.papi;
public class ParserTest {
    static String run(String text) {
        return Parser.parse(text,(id,k)->id.equals("p") && k.equals("a_b") ? "✔" : null);
    }
    public static void main(String[] args) {
        assert run(null)==null;
        assert run("100% %P_a_b%%p_a_b% %x_b% %p_").equals("100% ✔✔ %x_b% %p_");
        assert run("%p_a_b%".repeat(257)).equals("✔".repeat(256)+"%p_a_b%");
        assert Parser.parse("%p_x%",(a,b)->"%p_x%").equals("%p_x%");
        assert run("x".repeat(33000)+"%p_a_b%").endsWith("%p_a_b%");
        assert Parser.parse("%p_x%",(a,b)->"x".repeat(4097)).equals("%p_x%");
        assert Parser.parse("%p_x%".repeat(17),(a,b)->"x".repeat(4096)).equals("%p_x%".repeat(17));
        for(int i=0;i<100000;i++) assert run("%p_a_b%/100%").equals("✔/100%");
        System.out.println("PASS: parser + 100000 iterations");
    }
}
