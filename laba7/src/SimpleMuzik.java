import java.io.*;
import java.net.*;
import java.util.concurrent.*;



public class SimpleMuzik {


    public static boolean downloadFile(String fileUrl, String savePath) {
        System.out.println("Скачивание: " + fileUrl);

        try {
            URL url = new URL(fileUrl);


            HttpURLConnection connection = (HttpURLConnection) url.openConnection();
            connection.setRequestMethod("GET");
            connection.setConnectTimeout(10000);
            connection.setReadTimeout(30000);


            int responseCode = connection.getResponseCode();
            if (responseCode != 200) {
                System.err.println("Ошибка HTTP: " + responseCode);
                return false;
            }


            long fileSize = connection.getContentLengthLong();
            System.out.println("Размер музыки: " + formatSize(fileSize));


            File outputFile = new File(savePath);
            outputFile.getParentFile().mkdirs();


            try (InputStream inputStream = connection.getInputStream();
                 FileOutputStream outputStream = new FileOutputStream(outputFile)) {

                byte[] buffer = new byte[8192];
                int bytesRead;
                long totalRead = 0;

                while ((bytesRead = inputStream.read(buffer)) != -1) {
                    outputStream.write(buffer, 0, bytesRead);
                    totalRead += bytesRead;


                    if (fileSize > 0) {
                        int progress = (int) ((totalRead * 100) / fileSize);
                        System.out.print("\rПрогресс: " + progress + "%");
                    }
                }

                System.out.println("\n✓ Музыка сохранена: " + savePath);
                return true;

            } catch (IOException e) {
                System.err.println("Ошибка при записи музыки : " + e.getMessage());
                return false;
            }

        } catch (MalformedURLException e) {
            System.err.println("Некорректный URL: " + e.getMessage());
            return false;
        } catch (IOException e) {
            System.err.println("Ошибка сети: " + e.getMessage());
            return false;
        }
    }


    public static Future<Boolean> downloadAsync(String fileUrl, String savePath) {
        ExecutorService executor = Executors.newSingleThreadExecutor();

        return executor.submit(() -> {
            boolean result = downloadFile(fileUrl, savePath);
            executor.shutdown();
            return result;
        });
    }


    public static void downloadMultiple(String[] urls, String[] paths) {
        ExecutorService executor = Executors.newFixedThreadPool(urls.length);

        for (int i = 0; i < urls.length; i++) {
            final int index = i;
            executor.submit(() -> {
                System.out.println("Поток " + Thread.currentThread().getName() +
                        " скачивает музыку  " + (index + 1));
                downloadFile(urls[index], paths[index]);
            });
        }

        executor.shutdown();
        try {
            executor.awaitTermination(10, TimeUnit.MINUTES);
            System.out.println("\nВся музыка  скачана!");
        } catch (InterruptedException e) {
            System.err.println("Загрузка прервана");
        }
    }


    public static boolean downloadResumable(String fileUrl, String savePath) throws IOException {
        File outputFile = new File(savePath);
        long existingSize = 0;


        if (outputFile.exists()) {
            existingSize = outputFile.length();
            System.out.println("Найдена частично скаченная музыка  (" + formatSize(existingSize) + ")");
        }

        URL url = new URL(fileUrl);
        HttpURLConnection connection = (HttpURLConnection) url.openConnection();
        connection.setRequestMethod("HEAD");
        long totalSize = connection.getContentLengthLong();

        if (existingSize >= totalSize) {
            System.out.println("Музыка уже полностью скачана ");
            return true;
        }


        connection = (HttpURLConnection) url.openConnection();
        connection.setRequestProperty("Range", "bytes=" + existingSize + "-");

        try (InputStream inputStream = connection.getInputStream();
             FileOutputStream outputStream = new FileOutputStream(savePath, true)) {

            byte[] buffer = new byte[8192];
            int bytesRead;
            long totalRead = existingSize;

            while ((bytesRead = inputStream.read(buffer)) != -1) {
                outputStream.write(buffer, 0, bytesRead);
                totalRead += bytesRead;

                int progress = (int) ((totalRead * 100) / totalSize);
                System.out.print("\rПрогресс: " + progress + "% (" +
                        formatSize(totalRead) + "/" + formatSize(totalSize) + ")");
            }

            System.out.println("\n✓ Загрузка завершена");
            return true;

        } catch (IOException e) {
            System.err.println("Ошибка при возобновлении загрузки: " + e.getMessage());
            return false;
        }
    }


    private static String formatSize(long bytes) {
        if (bytes < 1024) return bytes + " B";
        if (bytes < 1024 * 1024) return String.format("%.1f KB", bytes / 1024.0);
        if (bytes < 1024 * 1024 * 1024) return String.format("%.1f MB", bytes / (1024.0 * 1024.0));
        return String.format("%.1f GB", bytes / (1024.0 * 1024.0 * 1024.0));
    }


    public static void showMenu() {
        System.out.println("\n ПРОСТОЙ ЗАГРУЗЧИК Музыки  ");
        System.out.println("1. Скачать одну музыку ");
        System.out.println("2. Скачать несколько треков ");
        System.out.println("3. Возобновить загрузку");
        System.out.println("4. Выход");
        System.out.print("Выберите вариант: ");
    }


    public static void main(String[] args) {
        if (args.length == 2) {

            String url = args[0];
            String path = args[1];
            downloadFile(url, path);

        } else {

            try (BufferedReader reader = new BufferedReader(new InputStreamReader(System.in))) {
                boolean running = true;

                while (running) {
                    showMenu();
                    String choice = reader.readLine();

                    switch (choice) {
                        case "1":
                            System.out.print("Введите URL файла: ");
                            String url = reader.readLine();
                            System.out.print("Введите путь для сохранения: ");
                            String path = reader.readLine();

                            System.out.println("\n1. Синхронная загрузка");
                            System.out.println("2. Асинхронная загрузка");
                            System.out.print("Выберите тип: ");
                            String type = reader.readLine();

                            if ("1".equals(type)) {
                                downloadFile(url, path);
                            } else {
                                downloadAsync(url, path);
                                System.out.println("Загрузка начата в фоновом режиме...");
                            }
                            break;

                        case "2":
                            System.out.print("Сколько плейлистов  скачать? ");
                            int count = Integer.parseInt(reader.readLine());
                            String[] urls = new String[count];
                            String[] paths = new String[count];

                            for (int i = 0; i < count; i++) {
                                System.out.print("\nURL музыка  " + (i + 1) + ": ");
                                urls[i] = reader.readLine();
                                System.out.print("Путь для музыки  " + (i + 1) + ": ");
                                paths[i] = reader.readLine();
                            }

                            downloadMultiple(urls, paths);
                            break;

                        case "3":
                            System.out.print("Введите URL музыки : ");
                            String resumeUrl = reader.readLine();
                            System.out.print("Введите путь к частично скачанной музыке : ");
                            String resumePath = reader.readLine();
                            downloadResumable(resumeUrl, resumePath);
                            break;

                        case "4":
                            running = false;
                            System.out.println("Выход из программы...");
                            break;

                        default:
                            System.out.println("Неверный выбор");
                    }
                }

            } catch (IOException e) {
                System.err.println("Ошибка ввода: " + e.getMessage());
            } catch (NumberFormatException e) {
                System.err.println("Некорректный номер");
            }
        }
    }
}