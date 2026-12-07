{
  "apps": [{
    "name": "noah-relay",
    "script": "server.js",
    "instances": 1,
    "watch": false,
    "env": {
      "NODE_ENV": "production",
      "PORT": 8080
    },
    "error_file": "logs/error.log",
    "out_file": "logs/out.log",
    "log_date_format": "YYYY-MM-DD HH:mm:ss"
  }]
}
